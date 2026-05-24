package net.aigrama.travel.reimburse.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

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

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private AppUserDetailsService appUserDetailsService;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthService authService;

    private User user;
    private AppUserDetails userDetails;

    @BeforeEach
    void setUp() {
        user = new User();
        ReflectionTestUtils.setField(user, "id", 42L);
        user.setEmail("employee@corp.test");
        user.setFirstName("Emp");
        user.setLastName("Loyee");
        user.setPasswordHash("encoded");
        user.getRoles().add(RoleName.EMPLOYEE);

        userDetails = new AppUserDetails(user);

        when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);
        when(jwtTokenProvider.getRefreshTokenExpirationSeconds()).thenReturn(604800L);
        when(jwtTokenProvider.generateAccessToken(any())).thenReturn("access-token");
    }

    @Test
    void registerShouldCreateEmployeeAndReturnTokens() {
        RegisterRequest request = new RegisterRequest(
            "Jane",
            "Doe",
            "Engineering",
            "jane@corp.test",
            "Password123"
        );

        when(userRepository.existsByEmailIgnoreCase(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("encoded-pw");
        when(appUserDetailsService.loadUserByUsername("jane@corp.test")).thenReturn(userDetails);

        AuthResponse response = authService.register(request);

        assertEquals("Bearer", response.tokenType());
        assertEquals("access-token", response.accessToken());
        assertEquals(3600L, response.accessTokenExpiresInSeconds());
        assertNotNull(response.refreshToken());
        assertEquals(Set.of("EMPLOYEE"), response.roles());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertEquals("jane@corp.test", saved.getEmail());
        assertEquals("encoded-pw", saved.getPasswordHash());
        assertEquals(Set.of(RoleName.EMPLOYEE), saved.getRoles());

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void loginShouldAuthenticateAndRotateRefreshToken() {
        LoginRequest request = new LoginRequest("employee@corp.test", "Password123");

        when(appUserDetailsService.loadUserByUsername("employee@corp.test")).thenReturn(userDetails);

        AuthResponse response = authService.login(request);

        assertEquals("access-token", response.accessToken());
        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(refreshTokenRepository).deleteByUserId(eq(42L));
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void registerShouldFailWhenEmailExists() {
        RegisterRequest request = new RegisterRequest(
            "Jane",
            "Doe",
            "Engineering",
            "jane@corp.test",
            "Password123"
        );

        when(userRepository.existsByEmailIgnoreCase(request.email())).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> authService.register(request));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void refreshShouldRejectExpiredToken() {
        RefreshToken expired = new RefreshToken();
        expired.setUser(user);
        expired.setTokenHash("hash");
        expired.setExpiresAt(Instant.now().minusSeconds(30));
        expired.setRevoked(false);

        when(refreshTokenRepository.findByTokenHashAndRevokedFalse(any())).thenReturn(Optional.of(expired));

        assertThrows(IllegalArgumentException.class, () -> authService.refresh(new RefreshTokenRequest("raw-token")));

        verify(refreshTokenRepository).save(expired);
    }
}
