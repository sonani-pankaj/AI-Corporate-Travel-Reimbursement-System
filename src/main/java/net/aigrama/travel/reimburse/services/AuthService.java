package net.aigrama.travel.reimburse.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import net.aigrama.travel.reimburse.dto.auth.AuthResponse;
import net.aigrama.travel.reimburse.dto.auth.LoginRequest;
import net.aigrama.travel.reimburse.dto.auth.RefreshTokenRequest;
import net.aigrama.travel.reimburse.dto.auth.RegisterRequest;
import net.aigrama.travel.reimburse.entities.RefreshToken;
import net.aigrama.travel.reimburse.entities.RoleName;
import net.aigrama.travel.reimburse.entities.User;
import net.aigrama.travel.reimburse.repositories.RefreshTokenRepository;
import net.aigrama.travel.reimburse.repositories.UserRepository;
import net.aigrama.travel.reimburse.security.AppUserDetails;
import net.aigrama.travel.reimburse.security.AppUserDetailsService;
import net.aigrama.travel.reimburse.security.JwtTokenProvider;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final AppUserDetailsService appUserDetailsService;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
        UserRepository userRepository,
        RefreshTokenRepository refreshTokenRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        AppUserDetailsService appUserDetailsService,
        JwtTokenProvider jwtTokenProvider
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.appUserDetailsService = appUserDetailsService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new IllegalArgumentException("Email is already registered");
        }

        User user = new User();
        user.setEmail(request.email().trim().toLowerCase());
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setDepartment(request.department() == null ? null : request.department().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.getRoles().add(RoleName.EMPLOYEE);

        userRepository.save(user);

        AppUserDetails userDetails = (AppUserDetails) appUserDetailsService.loadUserByUsername(user.getEmail());
        return issueTokens(userDetails);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        AppUserDetails userDetails = (AppUserDetails) appUserDetailsService.loadUserByUsername(request.email());

        refreshTokenRepository.deleteByUserId(userDetails.getUser().getId());

        return issueTokens(userDetails);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        String refreshToken = request.refreshToken();
        String tokenHash = hashToken(refreshToken);

        RefreshToken persistedToken = refreshTokenRepository.findByTokenHashAndRevokedFalse(tokenHash)
            .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));

        if (persistedToken.getExpiresAt().isBefore(Instant.now())) {
            persistedToken.setRevoked(true);
            refreshTokenRepository.save(persistedToken);
            throw new IllegalArgumentException("Refresh token has expired");
        }

        persistedToken.setRevoked(true);
        refreshTokenRepository.save(persistedToken);

        AppUserDetails userDetails = (AppUserDetails) appUserDetailsService.loadUserByUsername(persistedToken.getUser().getEmail());
        return issueTokens(userDetails);
    }

    @Transactional
    public void logout(String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        refreshTokenRepository.findByTokenHashAndRevokedFalse(tokenHash).ifPresent(token -> {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        });
    }

    private AuthResponse issueTokens(AppUserDetails userDetails) {
        String accessToken = jwtTokenProvider.generateAccessToken(userDetails);
        String refreshTokenRaw = UUID.randomUUID().toString() + "." + UUID.randomUUID();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(userDetails.getUser());
        refreshToken.setTokenHash(hashToken(refreshTokenRaw));
        refreshToken.setExpiresAt(Instant.now().plusSeconds(jwtTokenProvider.getRefreshTokenExpirationSeconds()));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);

        Set<String> roles = userDetails.getUser().getRoles().stream()
            .map(Enum::name)
            .collect(Collectors.toSet());

        return new AuthResponse(
            "Bearer",
            accessToken,
            jwtTokenProvider.getAccessTokenExpirationSeconds(),
            refreshTokenRaw,
            jwtTokenProvider.getRefreshTokenExpirationSeconds(),
            userDetails.getUsername(),
            roles
        );
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
