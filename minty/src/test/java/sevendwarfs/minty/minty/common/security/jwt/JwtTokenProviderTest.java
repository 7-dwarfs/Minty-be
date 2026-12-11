package sevendwarfs.minty.minty.common.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "01234567890123456789012345678901안녕하세요Minty입니다";

    private SecretKey secretKey;
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        secretKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        jwtTokenProvider = new JwtTokenProvider(SECRET);
    }

    @Test
    @DisplayName("Bearer 헤더에서 토큰을 추출하고 공백을 제거한다")
    void resolveTokenExtractsAndTrimsBearerToken() {
        String token = jwtTokenProvider.resolveToken("Bearer  access-token  ");

        assertThat(token).isEqualTo("access-token");
    }

    @Test
    @DisplayName("Bearer 헤더가 없거나 형식이 잘못되면 null을 반환한다")
    void resolveTokenReturnsNullForMissingOrInvalidBearerHeader() {
        assertThat(jwtTokenProvider.resolveToken(null)).isNull();
        assertThat(jwtTokenProvider.resolveToken("access-token")).isNull();
    }

    @Test
    @DisplayName("토큰을 검증하고 숫자형 회원 ID를 반환한다")
    void parseClaimsAndGetMemberIdReturnNumericSubject() {
        String token = createToken(secretKey, "15", Instant.now().plusSeconds(60));

        Claims claims = jwtTokenProvider.parseClaims(token);

        assertThat(jwtTokenProvider.getMemberId(claims)).isEqualTo(15L);
    }

    @Test
    @DisplayName("만료된 토큰이면 예외가 발생한다")
    void parseClaimsRejectsExpiredToken() {
        String token = createToken(secretKey, "15", Instant.now().minusSeconds(60));

        assertThatThrownBy(() -> jwtTokenProvider.parseClaims(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("다른 키로 서명된 토큰이면 예외가 발생한다")
    void parseClaimsRejectsTokenSignedWithDifferentKey() {
        SecretKey differentKey = Jwts.SIG.HS256.key().build();
        String token = createToken(differentKey, "15", Instant.now().plusSeconds(60));

        assertThatThrownBy(() -> jwtTokenProvider.parseClaims(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("sub가 없으면 예외가 발생한다")
    void getMemberIdRejectsMissingSubject() {
        String token = Jwts.builder()
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(secretKey)
                .compact();
        Claims claims = jwtTokenProvider.parseClaims(token);

        assertThatThrownBy(() -> jwtTokenProvider.getMemberId(claims))
                .isInstanceOf(MalformedJwtException.class);
    }

    @Test
    @DisplayName("sub가 숫자가 아니면 예외가 발생한다")
    void getMemberIdRejectsNonNumericSubject() {
        String token = createToken(secretKey, "member@example.com", Instant.now().plusSeconds(60));
        Claims claims = jwtTokenProvider.parseClaims(token);

        assertThatThrownBy(() -> jwtTokenProvider.getMemberId(claims))
                .isInstanceOf(MalformedJwtException.class);
    }

    private String createToken(SecretKey signingKey, String subject, Instant expiration) {
        return Jwts.builder()
                .subject(subject)
                .expiration(Date.from(expiration))
                .signWith(signingKey)
                .compact();
    }
}
