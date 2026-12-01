package com.example.wallet_service.modules.wallet;

import com.example.wallet_service.modules.identity.IdentityUserClient;
import com.example.wallet_service.modules.wallet.dto.request.DepositRequest;
import com.example.wallet_service.modules.wallet.dto.response.WalletResponse;
import com.example.wallet_service.modules.wallet.entity.Wallet;
import com.example.wallet_service.modules.wallet.repository.WalletRepository;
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
    private final IdentityUserClient identityUserClient;

    public WalletService(WalletRepository walletRepository, IdentityUserClient identityUserClient) {
        this.walletRepository = walletRepository;
        this.identityUserClient = identityUserClient;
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
        if (wallet.getBalance().add(amount).compareTo(MAX_BALANCE) > 0) {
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
}
