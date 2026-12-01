package com.example.money_movement_service.modules.transaction;

import com.example.money_movement_service.common.enums.Currency;
import com.example.money_movement_service.security.AuthPrincipal;
import com.example.money_movement_service.modules.payment.provider.PaymentProvider;
import com.example.money_movement_service.modules.payment.provider.PaymentResult;
import com.example.money_movement_service.modules.transaction.client.WalletClient;
import com.example.money_movement_service.modules.transaction.dto.request.DepositRequest;
import com.example.money_movement_service.modules.transaction.dto.request.WithdrawalRequest;
import com.example.money_movement_service.modules.transaction.dto.response.TransactionResponse;
import com.example.money_movement_service.modules.transaction.entity.Transaction;
import com.example.money_movement_service.modules.transaction.enums.TransactionStatus;
import com.example.money_movement_service.modules.transaction.enums.TransactionType;
import com.example.money_movement_service.modules.transaction.mapper.TransactionMapper;
import com.example.money_movement_service.modules.transaction.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class TransactionServiceImpl implements TransactionService {

    private final WalletClient walletClient;
    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final PaymentProvider paymentProvider;
    private final TransactionTemplate transactionTemplate;

    //receives persistence, wallet API, mapping, provider, and transaction infrastructure
    public TransactionServiceImpl(
        WalletClient walletClient,
        TransactionRepository transactionRepository,
        TransactionMapper transactionMapper,
        PaymentProvider paymentProvider,
        PlatformTransactionManager transactionManager
    ) {
        this.walletClient = walletClient;
        this.transactionRepository = transactionRepository;
        this.transactionMapper = transactionMapper;
        this.paymentProvider = paymentProvider;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    //prepares a deposit, calls the provider without a database transaction, and settles its result
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public TransactionResponse deposit(DepositRequest request) {
        //gets the owner only from the authenticated security principal
        Long userId = getAuthenticatedUserId();

        //commits the pending deposit before any external provider request
        TransactionPreparation preparation = transactionTemplate.execute(status -> prepareDeposit(userId, request));
        if (preparation.existingResponse() != null) {
            return preparation.existingResponse();
        }

        Transaction transaction = preparation.transaction();
        //calls the provider after the preparation transaction has committed
        PaymentResult paymentResult = paymentProvider.deposit(transaction);

        //completes a successful wallet reservation and updates its transaction status
        return transactionTemplate.execute(status ->
            settleDeposit(userId, transaction.getReference(), paymentResult)
        );
    }

    //reserves a withdrawal, calls the provider outside database transactions, and settles its result
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public TransactionResponse withdraw(WithdrawalRequest request) {
        //gets the owner only from the authenticated security principal
        Long userId = getAuthenticatedUserId();

        //commits the withdrawal reservation and pending transaction before the provider request
        TransactionPreparation preparation = transactionTemplate.execute(status ->
            prepareWithdrawal(userId, request)
        );
        if (preparation.existingResponse() != null) {
            return preparation.existingResponse();
        }

        Transaction transaction = preparation.transaction();
        //calls the provider after the reservation transaction has committed
        PaymentResult paymentResult = paymentProvider.withdraw(transaction);

        //atomically confirms or releases the reserved withdrawal and updates its status
        return transactionTemplate.execute(status ->
            settleWithdrawal(userId, transaction.getReference(), paymentResult)
        );
    }

    //returns a transaction only when it belongs to the authenticated user
    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(String reference) {
        //gets the owner only from the authenticated security principal
        Long userId = getAuthenticatedUserId();

        //queries by both reference and owner to avoid exposing another user's transaction
        Transaction transaction = transactionRepository.findByReferenceAndUserId(reference, userId)
            .orElseThrow(() -> new TransactionException(HttpStatus.NOT_FOUND, "Transaction not found"));
        return transactionMapper.toResponse(transaction);
    }

    //returns a paginated transaction list scoped to the authenticated user
    @Override
    @Transactional(readOnly = true)
    public Page<TransactionResponse> getMyTransactions(Pageable pageable) {
        //gets the owner only from the authenticated security principal
        Long userId = getAuthenticatedUserId();

        //loads and maps only the authenticated user's transactions
        return transactionRepository.findAllByUserId(userId, pageable).map(transactionMapper::toResponse);
    }

    //validates a deposit and persists its pending transaction before provider processing
    private TransactionPreparation prepareDeposit(Long userId, DepositRequest request) {
        validateAmount(request.amount(), "Deposit");

        Transaction existing = transactionRepository
            .findByUserIdAndIdempotencyKey(userId, request.idempotencyKey())
            .orElse(null);
        if (existing != null) {
            return new TransactionPreparation(
                null,
                returnExistingOrReject(existing, TransactionType.DEPOSIT, request.amount(), request.currency())
            );
        }

        String reference = generateReference();
        WalletClient.WalletAccount wallet = walletClient.reserveDeposit(
            userId,
            reference,
            request.amount(),
            request.currency()
        );

        Transaction transaction = saveWithWalletReservation(
            userId,
            wallet,
            TransactionType.DEPOSIT,
            request.amount(),
            request.currency(),
            request.idempotencyKey(),
            reference
        );
        return new TransactionPreparation(transaction, null);
    }

    //validates available funds and commits a pending withdrawal with its amount reserved
    private TransactionPreparation prepareWithdrawal(Long userId, WithdrawalRequest request) {
        validateAmount(request.amount(), "Withdrawal");

        Transaction existing = transactionRepository
            .findByUserIdAndIdempotencyKey(userId, request.idempotencyKey())
            .orElse(null);
        if (existing != null) {
            return new TransactionPreparation(
                null,
                returnExistingOrReject(existing, TransactionType.WITHDRAWAL, request.amount(), request.currency())
            );
        }

        String reference = generateReference();
        WalletClient.WalletAccount wallet = walletClient.reserveWithdrawal(
            userId,
            reference,
            request.amount(),
            request.currency()
        );

        Transaction transaction = saveWithWalletReservation(
            userId,
            wallet,
            TransactionType.WITHDRAWAL,
            request.amount(),
            request.currency(),
            request.idempotencyKey(),
            reference
        );
        return new TransactionPreparation(transaction, null);
    }

    //applies the provider result and completes the wallet reservation after deposit success
    private TransactionResponse settleDeposit(Long userId, String reference, PaymentResult paymentResult) {
        Transaction transaction = findTransaction(userId, reference);
        transaction.recordProviderReference(paymentResult.providerReference());

        switch (paymentResult.paymentStatus()) {
            case SUCCESS -> {
                walletClient.completeReservation(userId, transaction.getReference());
                transaction.complete(paymentResult.providerReference());
            }
            case FAILED -> {
                walletClient.releaseReservation(userId, transaction.getReference());
                transaction.fail(paymentResult.failureReason());
            }
            case PENDING -> transaction.markProcessing();
        }
        transactionRepository.flush();
        return transactionMapper.toResponse(transaction);
    }

    //confirms a successful withdrawal or restores its reservation after provider failure
    private TransactionResponse settleWithdrawal(Long userId, String reference, PaymentResult paymentResult) {
        Transaction transaction = findTransaction(userId, reference);
        transaction.recordProviderReference(paymentResult.providerReference());

        switch (paymentResult.paymentStatus()) {
            case SUCCESS -> {
                walletClient.completeReservation(userId, transaction.getReference());
                transaction.complete(paymentResult.providerReference());
            }
            case FAILED -> {
                walletClient.releaseReservation(userId, transaction.getReference());
                transaction.fail(paymentResult.failureReason());
            }
            case PENDING -> transaction.markProcessing();
        }
        transactionRepository.flush();
        return transactionMapper.toResponse(transaction);
    }

    private Transaction saveWithWalletReservation(
        Long userId,
        WalletClient.WalletAccount wallet,
        TransactionType transactionType,
        BigDecimal amount,
        Currency currency,
        String idempotencyKey,
        String reference
    ) {
        try {
            return transactionRepository.saveAndFlush(
                new Transaction(
                    userId,
                    wallet.id(),
                    transactionType,
                    amount,
                    currency,
                    idempotencyKey,
                    reference
                )
            );
        } catch (DataAccessException exception) {
            try {
                walletClient.releaseReservation(userId, reference);
            } catch (TransactionException compensationException) {
                exception.addSuppressed(compensationException);
            }
            throw exception;
        }
    }

    //loads a transaction owned by the authenticated user for provider-result settlement
    private Transaction findTransaction(Long userId, String reference) {
        return transactionRepository.findByReferenceAndUserId(reference, userId)
            .orElseThrow(() -> new TransactionException(HttpStatus.NOT_FOUND, "Transaction not found"));
    }

    //rejects amounts that are absent or not positive
    private void validateAmount(BigDecimal amount, String operation) {
        if (amount == null || amount.signum() <= 0) {
            throw new TransactionException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                operation + " amount must be greater than zero"
            );
        }
        if (amount.scale() > 2 || amount.precision() - amount.scale() > 17) {
            throw new TransactionException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                operation + " amount must have at most 17 integer digits and 2 decimal places"
            );
        }
    }

    //returns a previous idempotent result only when its original request matches
    private TransactionResponse returnExistingOrReject(
        Transaction existing,
        TransactionType requestedType,
        BigDecimal requestedAmount,
        Currency requestedCurrency
    ) {
        if (existing.getTransactionType() != requestedType
            || existing.getAmount().compareTo(requestedAmount) != 0
            || existing.getCurrency() != requestedCurrency) {
            throw new TransactionException(
                HttpStatus.CONFLICT,
                "Idempotency key has already been used for a different transaction"
            );
        }
        return transactionMapper.toResponse(existing);
    }

    //creates a unique internal transaction reference
    private String generateReference() {
        return "TXN-" + UUID.randomUUID();
    }

    //gets the current user's identifier without accepting identity from the request
    private Long getAuthenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new TransactionException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return principal.userId();
    }

    //holds either a newly persisted transaction or an existing idempotent response
    private record TransactionPreparation(Transaction transaction, TransactionResponse existingResponse) {
    }
}
