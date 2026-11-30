package com.example.identity_service.modules.auth;

import com.example.identity_service.modules.auth.dto.request.LoginRequest;
import com.example.identity_service.modules.auth.dto.request.RegisterRequest;
import com.example.identity_service.modules.auth.dto.response.AuthResponse;
import com.example.identity_service.modules.auth.entity.AuthSession;
import com.example.identity_service.modules.auth.entity.BlockedAccessToken;
import com.example.identity_service.modules.auth.entity.User;
import com.example.identity_service.modules.auth.enums.RoleEnum;
import com.example.identity_service.modules.auth.repository.AuthSessionRepository;
import com.example.identity_service.modules.auth.repository.BlockedAccessTokenRepository;
import com.example.identity_service.modules.auth.repository.UserRepository;
import com.example.identity_service.modules.auth.security.AuthPrincipal;
import com.example.identity_service.modules.auth.utils.JwtTokenService;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;



@Service
public class AuthService {

    private final UserRepository userRepository;
    private final AuthSessionRepository authSessionRepository;
    private final BlockedAccessTokenRepository blockedAccessTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AuthService(
        UserRepository userRepository,
        AuthSessionRepository authSessionRepository,
        BlockedAccessTokenRepository blockedAccessTokenRepository,
        PasswordEncoder passwordEncoder,
        JwtTokenService jwtTokenService
    ) {
        this.userRepository = userRepository;
        this.authSessionRepository = authSessionRepository;
        this.blockedAccessTokenRepository = blockedAccessTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }


    @Transactional
    public void register(RegisterRequest request) {
        //registers a standard user account
        //normalizes the username before checking availability
        String username = normalizeUsername(request.username());
        if (userRepository.existsByUsername(username)) {
            throw new AuthException(HttpStatus.CONFLICT, "Username is already taken");
        }

        //creates and saves the user with an encoded password and standard role
        User user = new User(username, passwordEncoder.encode(request.password()), RoleEnum.USER);
        userRepository.save(user);
    }

    @Transactional
    public AuthResponse adminLogin(LoginRequest request) {
        //starts an admin login flow that requires an administrator account
        return login(request, RoleEnum.ADMIN);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        //starts a standard user login flow
        return login(request, RoleEnum.USER);
    }

    @Transactional
    public void logout(AuthPrincipal principal) {
        //logs out the authenticated session only
        //loads the user and verifies that the presented session belongs to that user
        User user = findUser(principal.userId());
        AuthSession session = findSession(principal.sessionId(), user.getId());

        //revokes the session and blocks the current access token
        session.revoke();
        blockedAccessTokenRepository.save(new BlockedAccessToken(principal.jti()));
    }

    @Transactional
    public void logoutAll(AuthPrincipal principal) {
        //logs out every active session belonging to the authenticated user
        //locks and loads all sessions owned by the user
        User user = findUser(principal.userId());
        List<AuthSession> sessions = authSessionRepository.findAllByUserIdForUpdate(user.getId());

        //revokes each session
        for (AuthSession session : sessions) {
            session.revoke();
        }

        //invalidates existing access tokens and blocks the token used for this request
        user.incrementTokenVersion();
        blockedAccessTokenRepository.save(new BlockedAccessToken(principal.jti()));
    }

    private AuthResponse login(LoginRequest request, RoleEnum requiredRole) {
        //authenticates a username and password and creates an access token
        //normalizes the username and loads the account
        String username = normalizeUsername(request.username());
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        //verifies the password and ensures the account has the required role
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        if (user.getRole() != requiredRole) {
            throw new AuthException(HttpStatus.FORBIDDEN, "Account is not permitted to use this login");
        }

        //creates a new session and generates an access token
        AuthSession session = authSessionRepository.save(new AuthSession(user));
        String accessToken = jwtTokenService.generateAccessToken(user, session);
        return new AuthResponse(accessToken);
    }

    private User findUser(Long userId) {
        //loads a user or throws a not-found authentication service error
        return userRepository.findById(userId)
            .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private AuthSession findSession(Long sessionId, Long userId) {
        //loads an active session that belongs to the requested user
        return authSessionRepository.findByIdAndUser_Id(sessionId, userId)
            .filter(session -> !session.isRevoked())
            .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "Session is not active"));
    }

    private String normalizeUsername(String username) {
        //normalizes usernames consistently during registration and login
        return username.strip().toLowerCase(Locale.ROOT);
    }
}
