package sevendwarfs.minty.minty.common.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private JwtTokenProvider jwtTokenProvider;
    private MemberRepository memberRepository;
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        jwtTokenProvider = mock(JwtTokenProvider.class);
        memberRepository = mock(MemberRepository.class);
        jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtTokenProvider, memberRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("유효한 액세스 토큰이면 회원 ID 인증정보를 등록한다")
    void validAccessTokenRegistersMemberIdAuthentication() throws Exception {
        // given
        MockHttpServletRequest request = requestWithAuthorization("Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();
        Claims claims = mock(Claims.class);
        when(jwtTokenProvider.resolveToken("Bearer valid-token")).thenReturn("valid-token");
        when(jwtTokenProvider.parseClaims("valid-token")).thenReturn(claims);
        when(jwtTokenProvider.getMemberId(claims)).thenReturn(15L);
        when(memberRepository.existsByIdAndStatusAndWithdrawnAtIsNull(15L, MemberStatus.ACTIVE)).thenReturn(true);

        // when
        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        // then
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(15L);
        assertThat(authentication.getCredentials()).isNull();
        assertThat(authentication.getAuthorities()).isEmpty();
        assertThat(filterChain.getRequest()).isSameAs(request);
        verify(jwtTokenProvider, times(1)).parseClaims("valid-token");
        verify(jwtTokenProvider, times(1)).getMemberId(claims);
    }

    @Test
    @DisplayName("탈퇴 회원의 액세스 토큰은 401로 거부한다")
    void withdrawnMemberTokenReturnsUnauthorized() throws Exception {
        MockHttpServletRequest request = requestWithAuthorization("Bearer withdrawn-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();
        Claims claims = mock(Claims.class);
        when(jwtTokenProvider.resolveToken("Bearer withdrawn-token")).thenReturn("withdrawn-token");
        when(jwtTokenProvider.parseClaims("withdrawn-token")).thenReturn(claims);
        when(jwtTokenProvider.getMemberId(claims)).thenReturn(15L);
        when(memberRepository.existsByIdAndStatusAndWithdrawnAtIsNull(15L, MemberStatus.ACTIVE)).thenReturn(false);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("UNAUTHORIZED");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(filterChain.getRequest()).isNull();
    }

    @Test
    @DisplayName("액세스 토큰이 없으면 인증정보 없이 다음 필터로 진행한다")
    void missingAccessTokenContinuesWithoutAuthentication() throws Exception {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();
        when(jwtTokenProvider.resolveToken(null)).thenReturn(null);

        // when
        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(filterChain.getRequest()).isSameAs(request);
        verify(jwtTokenProvider, never()).parseClaims(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("유효하지 않은 액세스 토큰이면 401 응답을 반환한다")
    void invalidAccessTokenReturnsUnauthorized() throws Exception {
        // given
        MockHttpServletRequest request = requestWithAuthorization("Bearer invalid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();
        when(jwtTokenProvider.resolveToken("Bearer invalid-token")).thenReturn("invalid-token");
        when(jwtTokenProvider.parseClaims("invalid-token"))
                .thenThrow(new MalformedJwtException("invalid token"));

        // when
        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("INVALID_TOKEN");
        assertThat(filterChain.getRequest()).isNull();
        verify(jwtTokenProvider, never()).getMemberId(org.mockito.ArgumentMatchers.any(Claims.class));
    }

    @Test
    @DisplayName("만료된 토큰은 401로 거부하고 인증정보를 등록하지 않는다")
    void expiredAccessTokenReturnsUnauthorizedWithoutAuthentication() throws Exception {
        // given
        MockHttpServletRequest request = requestWithAuthorization("Bearer expired-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();
        when(jwtTokenProvider.resolveToken("Bearer expired-token")).thenReturn("expired-token");
        when(jwtTokenProvider.parseClaims("expired-token"))
                .thenThrow(new ExpiredJwtException(null, null, "expired token"));

        // when
        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        // then
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("TOKEN_EXPIRED");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(filterChain.getRequest()).isNull();
    }

    @Test
    @DisplayName("기존 인증정보가 있으면 덮어쓰지 않는다")
    void existingAuthenticationIsNotOverwritten() throws Exception {
        // given
        MockHttpServletRequest request = requestWithAuthorization("Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();
        Authentication existingAuthentication = new UsernamePasswordAuthenticationToken(
                99L,
                null,
                Collections.emptyList()
        );
        SecurityContextHolder.getContext().setAuthentication(existingAuthentication);
        when(jwtTokenProvider.resolveToken("Bearer valid-token")).thenReturn("valid-token");

        // when
        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .isSameAs(existingAuthentication);
        assertThat(filterChain.getRequest()).isSameAs(request);
        verify(jwtTokenProvider, never()).parseClaims(org.mockito.ArgumentMatchers.anyString());
    }

    private MockHttpServletRequest requestWithAuthorization(String authorizationHeader) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", authorizationHeader);
        return request;
    }
}
