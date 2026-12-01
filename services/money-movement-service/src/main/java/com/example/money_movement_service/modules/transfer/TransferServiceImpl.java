package com.example.money_movement_service.modules.transfer;

import com.example.money_movement_service.common.enums.Currency;
import com.example.money_movement_service.security.AuthPrincipal;
import com.example.money_movement_service.modules.transaction.TransactionException;
import com.example.money_movement_service.modules.transaction.client.WalletClient;
import com.example.money_movement_service.modules.transaction.entity.Transaction;
import com.example.money_movement_service.modules.transaction.enums.TransactionType;
import com.example.money_movement_service.modules.transaction.repository.TransactionRepository;
import com.example.money_movement_service.modules.transfer.dto.request.CreateTransferRequest;
import com.example.money_movement_service.modules.transfer.dto.response.TransferResponse;
import com.example.money_movement_service.modules.transfer.entity.Transfer;
import com.example.money_movement_service.modules.transfer.enums.TransferStatus;
import com.example.money_movement_service.modules.transfer.mapper.TransferMapper;
import com.example.money_movement_service.modules.transfer.repository.TransferRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;



@Service
public class TransferServiceImpl implements TransferService {

    private final WalletClient walletClient;
    private final TransactionRepository transactionRepository;
    private final TransferRepository transferRepository;
    private final TransferMapper transferMapper;
    private final TransactionTemplate transactionTemplate;

    public TransferServiceImpl(
        WalletClient walletClient,
        TransactionRepository transactionRepository,
        TransferRepository transferRepository,
        TransferMapper transferMapper,
        PlatformTransactionManager transactionManager
    ) {
        this.walletClient = walletClient;
        this.transactionRepository = transactionRepository;
        this.transferRepository = transferRepository;
        this.transferMapper = transferMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }


    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public TransferResponse createTransfer(CreateTransferRequest request) {
        //validate the request, transfer funds through the wallet service, and persist the transfer ledger
        Long senderUserId = getAuthenticatedUserId();
        validateRequest(request, senderUserId);
        Long receiverUserId = request.receiverUserId();
        BigDecimal amount = request.amount();
        String transferReference = generateTransferReference();
        WalletClient.WalletTransfer walletTransfer;
        try {
            walletTransfer = walletClient.transfer(
                senderUserId,
                receiverUserId,
                transferReference,
                amount,
                request.currency()
            );
        } catch (TransactionException exception) {
            throw new TransferException(exception.getStatus(), exception.getMessage());
        }
        return transactionTemplate.execute(status -> persistTransfer(
            senderUserId,
            receiverUserId,
            walletTransfer,
            amount,
            request.currency(),
            transferReference
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public TransferResponse getTransfer(String reference) {
        //retrieve transfer details only for one of its authenticated participants
        //identify the requesting user only from the authenticated principal
        Long userId = getAuthenticatedUserId();

        //load a transfer by reference and report a not-found response when it does not exist
        Transfer transfer = transferRepository.findByReference(reference)
            .orElseThrow(() -> new TransferException(HttpStatus.NOT_FOUND, "Transfer not found"));

        //allow access only to the sender or receiver of this transfer
        if (!transfer.getSenderUserId().equals(userId)
            && !transfer.getReceiverUserId().equals(userId)) {
            throw new TransferException(HttpStatus.FORBIDDEN, "You are not allowed to view this transfer");
        }

        //map the authorized transfer to its response DTO
        return transferMapper.toResponse(transfer);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransferResponse> getTransferHistory(Pageable pageable) {
        //retrieve the authenticated user's transfer history with newest-first default sorting
        //identify the requesting user only from the authenticated principal
        Long userId = getAuthenticatedUserId();

        //apply newest-first ordering when the caller does not supply a sort
        Pageable effectivePageable = pageable.getSort().isSorted()
            ? pageable
            : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt"));

        //load transfers involving the user and map each entry to its response DTO
        return transferRepository.findAllInvolvingUser(userId, effectivePageable)
            .map(transferMapper::toResponse);
    }

    private void validateRequest(CreateTransferRequest request, Long senderUserId) {
        //validate required request values and reject self-transfers
        if (request == null) {
            throw new TransferException(HttpStatus.BAD_REQUEST, "Transfer request is required");
        }
        if (request.receiverUserId() == null || request.receiverUserId() <= 0) {
            throw new TransferException(HttpStatus.UNPROCESSABLE_ENTITY, "Receiver user ID must be positive");
        }
        if (senderUserId.equals(request.receiverUserId())) {
            throw new TransferException(HttpStatus.UNPROCESSABLE_ENTITY, "A user cannot transfer money to themselves");
        }
        BigDecimal amount = request.amount();
        if (amount == null || amount.signum() <= 0
            || amount.scale() > 2
            || amount.precision() - amount.scale() > 17) {
            throw new TransferException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Transfer amount must be positive and have at most 17 integer digits and 2 decimal places"
            );
        }
        if (request.currency() == null) {
            throw new TransferException(HttpStatus.UNPROCESSABLE_ENTITY, "Transfer currency is required");
        }
    }

    private TransferResponse persistTransfer(Long senderUserId, Long receiverUserId, WalletClient.WalletTransfer walletTransfer, BigDecimal amount, Currency currency, String transferReference) {
        saveFinancialTransaction(
            senderUserId,
            walletTransfer.senderWalletId(),
            TransactionType.TRANSFER_OUT,
            amount,
            currency,
            "TRANSFER-OUT",
            transferReference
        );
        saveFinancialTransaction(
            receiverUserId,
            walletTransfer.receiverWalletId(),
            TransactionType.TRANSFER_IN,
            amount,
            currency,
            "TRANSFER-IN",
            transferReference
        );
        Transfer transfer = transferRepository.save(new Transfer(
            senderUserId,
            walletTransfer.senderWalletId(),
            receiverUserId,
            walletTransfer.receiverWalletId(),
            amount,
            currency,
            TransferStatus.COMPLETED,
            transferReference
        ));
        transactionRepository.flush();
        transferRepository.flush();
        return transferMapper.toResponse(transfer);
    }

    private void saveFinancialTransaction(Long userId, Long walletId, TransactionType transactionType, BigDecimal amount, Currency currency, String idempotencyPrefix, String transferReference) {
        Transaction transaction = new Transaction(
            userId,
            walletId,
            transactionType,
            amount,
            currency,
            idempotencyPrefix + "-" + transferReference,
            generateTransactionReference()
        );
        transaction.complete(null);
        transactionRepository.save(transaction);
    }

    private Long getAuthenticatedUserId() {
        //load the current user's ID without trusting any sender ID in the request
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new TransferException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return principal.userId();
    }

    private String generateTransferReference() {
        //generate an application reference for the transfer
        return "TRF-" + UUID.randomUUID();
    }

    private String generateTransactionReference() {
        //generate an application reference for a financial transaction
        return "TXN-" + UUID.randomUUID();
    }

}
