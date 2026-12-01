package com.example.wallet_service.modules.wallet;

import com.example.wallet_service.modules.identity.IdentityUserClient;
import com.example.wallet_service.modules.wallet.dto.request.DepositRequest;
import com.example.wallet_service.modules.wallet.dto.request.InternalWalletTransferRequest;
import com.example.wallet_service.modules.wallet.dto.request.WalletReservationRequest;
import com.example.wallet_service.modules.wallet.dto.response.InternalWalletTransferResponse;
import com.example.wallet_service.modules.wallet.dto.response.InternalWalletResponse;
import com.example.wallet_service.modules.wallet.dto.response.WalletResponse;
import com.example.wallet_service.modules.wallet.entity.Wallet;
import com.example.wallet_service.modules.wallet.entity.WalletReservation;
import com.example.wallet_service.modules.wallet.entity.WalletTransfer;
import com.example.wallet_service.modules.wallet.enums.WalletReservationStatus;
import com.example.wallet_service.modules.wallet.enums.WalletReservationType;
import com.example.wallet_service.modules.wallet.repository.WalletRepository;
import com.example.wallet_service.modules.wallet.repository.WalletReservationRepository;
import com.example.wallet_service.modules.wallet.repository.WalletTransferRepository;
import com.example.wallet_service.security.AuthPrincipal;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;



@Service
public class WalletService {

    //stores the largest balance supported by the wallet's database precision
    private static final BigDecimal MAX_BALANCE = new BigDecimal("99999999999999999.99");
    private final WalletRepository walletRepository;
    private final WalletReservationRepository walletReservationRepository;
    private final WalletTransferRepository walletTransferRepository;
    private final IdentityUserClient identityUserClient;

    public WalletService(
        WalletRepository walletRepository,
        WalletReservationRepository walletReservationRepository,
        WalletTransferRepository walletTransferRepository,
        IdentityUserClient identityUserClient
    ) {
        this.walletRepository = walletRepository;
        this.walletReservationRepository = walletReservationRepository;
        this.walletTransferRepository = walletTransferRepository;
        this.identityUserClient = identityUserClient;
    }

    @Transactional
    public InternalWalletTransferResponse transferForMoneyMovement(InternalWalletTransferRequest request) {
        validateTransferRequest(request);

        Long firstUserId = Math.min(request.senderUserId(), request.receiverUserId());
        Long secondUserId = Math.max(request.senderUserId(), request.receiverUserId());
        Wallet firstWallet = findWalletForUpdate(firstUserId);
        Wallet secondWallet = findWalletForUpdate(secondUserId);
        Wallet senderWallet = request.senderUserId().equals(firstUserId) ? firstWallet : secondWallet;
        Wallet receiverWallet = request.receiverUserId().equals(firstUserId) ? firstWallet : secondWallet;

        WalletTransfer existing = walletTransferRepository.findByReference(request.reference()).orElse(null);
        if (existing != null) {
            if (!existing.matches(request)) {
                throw new WalletException(HttpStatus.CONFLICT, "Wallet transfer reference has already been used");
            }
            return toInternalTransferResponse(existing);
        }

        if (!senderWallet.getCurrency().name().equals(request.currency())
            || !receiverWallet.getCurrency().name().equals(request.currency())) {
            throw new WalletException(HttpStatus.UNPROCESSABLE_ENTITY, "Transfer currency does not match both wallets");
        }
        if (senderWallet.getBalance().compareTo(request.amount()) < 0) {
            throw new WalletException(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient wallet balance");
        }
        BigDecimal reservedDeposits = activeDepositReservations(receiverWallet);
        if (receiverWallet.getBalance().add(reservedDeposits).add(request.amount()).compareTo(MAX_BALANCE) > 0) {
            throw new WalletException(HttpStatus.UNPROCESSABLE_ENTITY, "Maximum wallet balance exceeded");
        }

        senderWallet.withdraw(request.amount());
        receiverWallet.deposit(request.amount());
        WalletTransfer transfer = walletTransferRepository.saveAndFlush(new WalletTransfer(
            request.senderUserId(),
            senderWallet.getId(),
            request.receiverUserId(),
            receiverWallet.getId(),
            request.amount(),
            senderWallet.getCurrency(),
            request.reference()
        ));
        walletRepository.flush();
        return toInternalTransferResponse(transfer);
    }

    @Transactional
    public InternalWalletResponse reserveForMoneyMovement(Long userId, WalletReservationRequest request) {
        validateReservationRequest(request);
        Wallet wallet = findWalletForUpdate(userId);
        if (!wallet.getCurrency().name().equals(request.currency())) {
            throw new WalletException(HttpStatus.UNPROCESSABLE_ENTITY, "Transaction currency does not match wallet currency");
        }

        WalletReservation existing = walletReservationRepository
            .findByWallet_IdAndReference(wallet.getId(), request.reference())
            .orElse(null);
        if (existing != null) {
            if (!existing.matches(request.amount(), request.type())
                || existing.getStatus() != WalletReservationStatus.ACTIVE) {
                throw new WalletException(HttpStatus.CONFLICT, "Wallet reservation reference has already been used");
            }
            return toInternalResponse(wallet);
        }

        if (request.type() == WalletReservationType.DEPOSIT) {
            BigDecimal activeDeposits = activeDepositReservations(wallet);
            if (wallet.getBalance().add(activeDeposits).add(request.amount()).compareTo(MAX_BALANCE) > 0) {
                throw new WalletException(HttpStatus.UNPROCESSABLE_ENTITY, "Maximum wallet balance exceeded");
            }
        } else {
            if (wallet.getBalance().compareTo(request.amount()) < 0) {
                throw new WalletException(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient wallet balance");
            }
            wallet.withdraw(request.amount());
        }

        walletReservationRepository.saveAndFlush(
            new WalletReservation(wallet, request.reference(), request.amount(), request.type())
        );
        walletRepository.flush();
        return toInternalResponse(wallet);
    }

    @Transactional
    public void completeReservationForMoneyMovement(Long userId, String reference) {
        Wallet wallet = findWalletForUpdate(userId);
        WalletReservation reservation = findReservation(wallet, reference);
        if (reservation.getStatus() == WalletReservationStatus.COMPLETED) {
            return;
        }
        if (reservation.getStatus() == WalletReservationStatus.RELEASED) {
            throw new WalletException(HttpStatus.CONFLICT, "Released wallet reservation cannot be completed");
        }

        if (reservation.getType() == WalletReservationType.DEPOSIT) {
            wallet.deposit(reservation.getAmount());
        }
        reservation.complete();
        walletRepository.flush();
        walletReservationRepository.flush();
    }

    @Transactional
    public void releaseReservationForMoneyMovement(Long userId, String reference) {
        Wallet wallet = findWalletForUpdate(userId);
        WalletReservation reservation = walletReservationRepository
            .findByWallet_IdAndReference(wallet.getId(), reference)
            .orElse(null);
        if (reservation == null || reservation.getStatus() == WalletReservationStatus.RELEASED) {
            return;
        }
        if (reservation.getStatus() == WalletReservationStatus.COMPLETED) {
            throw new WalletException(HttpStatus.CONFLICT, "Completed wallet reservation cannot be released");
        }

        if (reservation.getType() == WalletReservationType.WITHDRAWAL) {
            wallet.deposit(reservation.getAmount());
        }
        reservation.release();
        walletRepository.flush();
        walletReservationRepository.flush();
    }


    @Transactional
    public WalletResponse createWallet(AuthPrincipal principal) {
        //creates a zero-balance USD wallet for the authenticated user
        //rejects duplicate wallets while the database unique constraint handles concurrent requests
        if (walletRepository.existsByUserId(principal.userId())) {
            throw new WalletException(HttpStatus.CONFLICT, "User already has a wallet");
        }
        if (!identityUserClient.userExists(principal.userId())) {
            throw new WalletException(HttpStatus.NOT_FOUND, "User not found");
        }

        //creates and saves a wallet with its owner and default values
        return toResponse(walletRepository.save(new Wallet(principal.userId())));
    }

    @Transactional
    public WalletResponse addToWallet(AuthPrincipal principal, DepositRequest request) {
        //validates and applies a deposit to the authenticated user's wallet
        //rejects missing, non-positive, or unsupported-precision deposit amounts
        BigDecimal amount = request == null ? null : request.amount();
        if (amount == null
            || amount.signum() <= 0
            || amount.stripTrailingZeros().scale() > 2
            || amount.precision() - amount.scale() > 17) {
            throw new WalletException(
                HttpStatus.BAD_REQUEST,
                "Deposit amount must be positive and have at most 17 integer digits and 2 decimal places"
            );
        }

        //locks the owner's wallet so simultaneous deposits cannot overwrite each other
        Wallet wallet = walletRepository.findByUserIdForUpdate(principal.userId())
            .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));

        //prevents the resulting balance from exceeding the database column's supported range
        if (wallet.getBalance().add(activeDepositReservations(wallet)).add(amount).compareTo(MAX_BALANCE) > 0) {
            throw new WalletException(HttpStatus.UNPROCESSABLE_ENTITY, "Maximum wallet balance exceeded");
        }

        //updates and flushes the wallet before building the response with its new timestamp
        wallet.deposit(amount);
        walletRepository.flush();
        return toResponse(wallet);
    }

    @Transactional(readOnly = true)
    public WalletResponse getMyWallet(AuthPrincipal principal) {
        //returns the authenticated user's wallet or reports that it does not exist
        //looks up a wallet only by the authenticated user's identifier
        Wallet wallet = walletRepository.findByUserId(principal.userId())
            .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));
        return toResponse(wallet);
    }

    private WalletResponse toResponse(Wallet wallet) {
        //maps the wallet entity to the API response DTO
        return new WalletResponse(
            wallet.getId(),
            wallet.getBalance(),
            wallet.getCurrency(),
            wallet.getCreatedAt(),
            wallet.getUpdatedAt()
        );
    }

    private Wallet findWalletForUpdate(Long userId) {
        return walletRepository.findByUserIdForUpdate(userId)
            .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));
    }

    private WalletReservation findReservation(Wallet wallet, String reference) {
        return walletReservationRepository.findByWallet_IdAndReference(wallet.getId(), reference)
            .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet reservation not found"));
    }

    private BigDecimal activeDepositReservations(Wallet wallet) {
        return walletReservationRepository.sumAmountsByWalletIdAndTypeAndStatus(
            wallet.getId(),
            WalletReservationType.DEPOSIT,
            WalletReservationStatus.ACTIVE
        );
    }

    private InternalWalletResponse toInternalResponse(Wallet wallet) {
        return new InternalWalletResponse(wallet.getId(), wallet.getBalance(), wallet.getCurrency());
    }

    private InternalWalletTransferResponse toInternalTransferResponse(WalletTransfer transfer) {
        return new InternalWalletTransferResponse(
            transfer.getSenderWalletId(),
            transfer.getReceiverWalletId(),
            transfer.getCurrency().name()
        );
    }

    private void validateTransferRequest(InternalWalletTransferRequest request) {
        BigDecimal amount = request == null ? null : request.amount();
        if (request == null
            || request.senderUserId() == null
            || request.senderUserId() <= 0
            || request.receiverUserId() == null
            || request.receiverUserId() <= 0
            || request.senderUserId().equals(request.receiverUserId())
            || request.reference() == null
            || request.reference().isBlank()
            || request.reference().length() > 40
            || amount == null
            || amount.signum() <= 0
            || amount.stripTrailingZeros().scale() > 2
            || amount.precision() - amount.scale() > 17
            || request.currency() == null
            || request.currency().isBlank()) {
            throw new WalletException(HttpStatus.BAD_REQUEST, "Wallet transfer request is invalid");
        }
    }

    private void validateReservationRequest(WalletReservationRequest request) {
        BigDecimal amount = request == null ? null : request.amount();
        if (request == null
            || request.reference() == null
            || request.reference().isBlank()
            || request.reference().length() > 100
            || amount == null
            || amount.signum() <= 0
            || amount.stripTrailingZeros().scale() > 2
            || amount.precision() - amount.scale() > 17
            || request.currency() == null
            || request.type() == null) {
            throw new WalletException(HttpStatus.BAD_REQUEST, "Wallet reservation request is invalid");
        }
    }
}
