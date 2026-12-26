package dev.dasell.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import dev.dasell.common.redis.RedisService;
import dev.dasell.user.data.enums.UserRole;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Component
@Slf4j
public class JwtTokenProvider {
    public static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private static final String REFRESH_KEY_PREFIX = "refresh:";
    private static final String BLACKLIST_KEY_PREFIX = "blacklist:";
    private static final String BLACKLIST_VALUE = "logout";
    private static final String TYPE_CLAIM = "type";
    private static final String ROLE_CLAIM = "role";
    private static final String ACCESS = "access";
    private static final String REFRESH = "refresh";

    private final SecretKey key;
    private final RedisService redisService;

    // AT 만료 시간
    @Value("${jwt.access-token.expire-time}")
    private long ACCESS_TOKEN_EXPIRE_TIME;

    // RT 만료 시간
    @Value("${jwt.refresh-token.expire-time}")
    private long REFRESH_TOKEN_EXPIRE_TIME;

    public JwtTokenProvider(@Value("${jwt.secret}") String secretKey,
                            RedisService redisService) {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.redisService = redisService;
    }

    private String createToken(String userId, String type, UserRole role, Date expireDate) {
        JwtBuilder builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId)
                .claim(TYPE_CLAIM, type)
                .expiration(expireDate)
                .signWith(key, Jwts.SIG.HS256);
        if (role != null) {
            builder.claim(ROLE_CLAIM, role.getValue());
        }
        return builder.compact();
    }

    public AuthenticationToken generateToken(Long userId, UserRole role) {
        String subject = userId.toString();
        long now = System.currentTimeMillis();
        String accessToken = createToken(subject, ACCESS, role, new Date(now + ACCESS_TOKEN_EXPIRE_TIME));
        String refreshToken = createToken(subject, REFRESH, null, new Date(now + REFRESH_TOKEN_EXPIRE_TIME));

        redisService.setValues(REFRESH_KEY_PREFIX + subject, refreshToken,
                Duration.ofMillis(REFRESH_TOKEN_EXPIRE_TIME));

        return AuthenticationToken.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    public String resolveToken(String bearerToken) {
        if (bearerToken != null && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }
        return null;
    }

    public void invalidateToken(String accessToken) {
        String username = parseClaims(accessToken).getSubject();

        Object storedRefreshToken = redisService.getValues(REFRESH_KEY_PREFIX + username);
        if (storedRefreshToken != null) {
            blacklistToken(storedRefreshToken.toString(), "Refresh Token", username);
            redisService.deleteValues(REFRESH_KEY_PREFIX + username);
            log.info("[invalidateToken] 저장된 Refresh Token이 Redis에서 삭제 됨: {}", username);
        }

        blacklistToken(accessToken, "Access Token", username);
    }

    private void blacklistToken(String token, String tokenName, String username) {
        long remainingTime = parseClaims(token).getExpiration().getTime() - System.currentTimeMillis();

        if (remainingTime <= 0) {
            log.info("[blacklistToken] 이미 만료된 {}이라 블랙리스트 등록 생략: {}", tokenName, username);
            return;
        }

        redisService.setValues(BLACKLIST_KEY_PREFIX + token, BLACKLIST_VALUE, Duration.ofMillis(remainingTime));
        log.info("[blacklistToken] {}이 블랙리스트에 등록 됨: {} (남은 시간: {}ms)", tokenName, username, remainingTime);
    }

    public String getUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isStoredRefreshToken(String username, String refreshToken) {
        Object storedRefreshToken = redisService.getValues(REFRESH_KEY_PREFIX + username);
        return storedRefreshToken != null && storedRefreshToken.toString().equals(refreshToken);
    }

    public boolean isBlacklisted(String token) {
        return redisService.hasKey(BLACKLIST_KEY_PREFIX + token);
    }

    public Authentication getAuthentication(String accessToken) {
        Claims claims = parseClaims(accessToken);
        List<SimpleGrantedAuthority> authorities =
                List.of(new SimpleGrantedAuthority(claims.get(ROLE_CLAIM, String.class)));
        return new UsernamePasswordAuthenticationToken(claims.getSubject(), null, authorities);
    }

    public boolean validateAccessToken(String token) {
        return validateToken(token) && ACCESS.equals(parseClaims(token).get(TYPE_CLAIM, String.class));
    }

    public boolean validateRefreshToken(String token) {
        return validateToken(token) && REFRESH.equals(parseClaims(token).get(TYPE_CLAIM, String.class));
    }

    private Claims parseClaims(String accessToken) {
        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(accessToken)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            return e.getClaims();
        }
    }

    private boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token);

            if (isBlacklisted(token)) {
                log.warn("[validateToken] 로그아웃 처리된 JWT 인증 요청");
                return false;
            }

            return true;
        } catch (SignatureException | MalformedJwtException e) {
            log.warn("[validateToken] 유효하지 않은 JWT 서명 요청: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            log.warn("[validateToken] 만료된 JWT 인증 요청: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.warn("[validateToken] 지원되지 않는 JWT 인증 요청: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.warn("[validateToken] JWT가 제출되지 않음: {}", e.getMessage());
        }
        return false;
    }
}
