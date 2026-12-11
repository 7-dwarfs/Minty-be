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
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String TEST_SECRET = "01234567890123456789012345678901안녕하세요Minty입니다";
    private static final long TEST_ACCESS_TOKEN_EXPIRATION_MILLIS = 60_000L;

    private SecretKey secretKey;
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        secretKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        jwtTokenProvider = new JwtTokenProvider(TEST_SECRET, TEST_ACCESS_TOKEN_EXPIRATION_MILLIS);
    }

    @Test
    @DisplayName("회원 ID로 서명된 Access Token을 생성한다")
    void createAccessTokenCreatesSignedToken() {
        // given
        Long memberId = 15L;

        // when
        String accessToken = jwtTokenProvider.createAccessToken(memberId);

        // then
        Claims claims = jwtTokenProvider.parseClaims(accessToken);
        assertThat(claims.getSubject()).isEqualTo("15");
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime())
                .isEqualTo(TEST_ACCESS_TOKEN_EXPIRATION_MILLIS);
    }

    @Test
    @DisplayName("회원 ID가 null이면 Access Token을 생성하지 않는다")
    void createAccessTokenRejectsNullMemberId() {
        // when & then
        assertThatThrownBy(() -> jwtTokenProvider.createAccessToken(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Bearer 헤더에서 토큰을 추출하고 공백을 제거한다")
    void resolveTokenExtractsAndTrimsBearerToken() {
        // given
        String authorizationHeader = "Bearer  access-token  ";

        // when
        String token = jwtTokenProvider.resolveToken(authorizationHeader);

        // then
        assertThat(token).isEqualTo("access-token");
    }

    @Test
    @DisplayName("Bearer 헤더가 없거나 형식이 잘못되면 null을 반환한다")
    void resolveTokenReturnsNullForMissingOrInvalidBearerHeader() {
        // given
        String missingHeader = null;
        String invalidHeader = "access-token";

        // when
        String missingHeaderToken = jwtTokenProvider.resolveToken(missingHeader);
        String invalidHeaderToken = jwtTokenProvider.resolveToken(invalidHeader);

        // then
        assertThat(missingHeaderToken).isNull();
        assertThat(invalidHeaderToken).isNull();
    }

    @Test
    @DisplayName("토큰을 검증하고 숫자형 회원 ID를 반환한다")
    void parseClaimsAndGetMemberIdReturnNumericSubject() {
        // given
        String token = createToken(secretKey, "15", Instant.now().plusSeconds(60));

        // when
        Claims claims = jwtTokenProvider.parseClaims(token);
        Long memberId = jwtTokenProvider.getMemberId(claims);

        // then
        assertThat(memberId).isEqualTo(15L);
        assertThatNoException().isThrownBy(() -> jwtTokenProvider.validateClaims(claims));
    }

    @Test
    @DisplayName("만료된 토큰이면 예외가 발생한다")
    void parseClaimsRejectsExpiredToken() {
        // given
        String token = createToken(secretKey, "15", Instant.now().minusSeconds(60));

        // when & then
        assertThatThrownBy(() -> jwtTokenProvider.parseClaims(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("다른 키로 서명된 토큰이면 예외가 발생한다")
    void parseClaimsRejectsTokenSignedWithDifferentKey() {
        // given
        SecretKey differentKey = Jwts.SIG.HS256.key().build();
        String token = createToken(differentKey, "15", Instant.now().plusSeconds(60));

        // when & then
        assertThatThrownBy(() -> jwtTokenProvider.parseClaims(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("sub가 없으면 예외가 발생한다")
    void getMemberIdRejectsMissingSubject() {
        // given
        String token = Jwts.builder()
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(secretKey)
                .compact();
        Claims claims = jwtTokenProvider.parseClaims(token);

        // when & then
        assertThatThrownBy(() -> jwtTokenProvider.getMemberId(claims))
                .isInstanceOf(MalformedJwtException.class);
    }

    @Test
    @DisplayName("필수 발급 및 만료 클레임이 없으면 검증에 실패한다")
    void validateClaimsRejectsMissingIssuedAt() {
        // given
        String token = Jwts.builder()
                .subject("15")
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(secretKey)
                .compact();
        Claims claims = jwtTokenProvider.parseClaims(token);

        // when & then
        assertThatThrownBy(() -> jwtTokenProvider.validateClaims(claims))
                .isInstanceOf(MalformedJwtException.class);
    }

    @Test
    @DisplayName("sub가 숫자가 아니면 예외가 발생한다")
    void getMemberIdRejectsNonNumericSubject() {
        // given
        String token = createToken(secretKey, "member@example.com", Instant.now().plusSeconds(60));
        Claims claims = jwtTokenProvider.parseClaims(token);

        // when & then
        assertThatThrownBy(() -> jwtTokenProvider.getMemberId(claims))
                .isInstanceOf(MalformedJwtException.class);
    }

    private String createToken(SecretKey signingKey, String subject, Instant expiration) {
        return Jwts.builder()
                .subject(subject)
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(expiration))
                .signWith(signingKey)
                .compact();
    }
}
