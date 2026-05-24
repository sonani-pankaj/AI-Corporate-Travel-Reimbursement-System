package net.aigrama.travel.reimburse.repositories;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import net.aigrama.travel.reimburse.entities.RefreshToken;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHashAndRevokedFalse(String tokenHash);

    void deleteByUserId(Long userId);

    void deleteByExpiresAtBefore(Instant threshold);
}
