package sevendwarfs.minty.minty.common.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import sevendwarfs.minty.minty.auth.service.AuthService.GitHubOAuth2User;

class JwtOAuthSuccessHandlerTest {

    @Test
    @DisplayName("OAuth 로그인 성공 시 회원의 access 토큰과 프로필 완료 상태를 응답한다")
    void oauthSuccessReturnsAccessTokenAndProfileStatus() throws Exception {
        // given
        JwtTokenProvider provider = mock(JwtTokenProvider.class);
        GitHubOAuth2User user = mock(GitHubOAuth2User.class);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(user);
        when(user.getMemberId()).thenReturn(15L);
        when(user.isProfileCompleted()).thenReturn(true);
        when(provider.createAccessToken(15L)).thenReturn("signed-access-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        new JwtOAuthSuccessHandler(provider, new OAuthPopupPage("http://localhost:5173")).onAuthenticationSuccess(
            new MockHttpServletRequest(), response, authentication);

        // then
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentType()).startsWith("text/html");
        assertThat(response.getContentAsString()).contains("window.opener.postMessage(");
        assertThat(response.getContentAsString()).contains("accessToken:'signed-access-token'");
        assertThat(response.getContentAsString()).contains("profileCompleted:true");
        assertThat(response.getContentAsString()).contains("'http://localhost:5173'");
        assertThat(response.getContentAsString()).contains("window.close()");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getHeader("Content-Security-Policy")).contains("script-src 'nonce-");
        assertThat(response.getRedirectedUrl()).isNull();
    }

    @Test
    @DisplayName("프론트엔드 origin이 없으면 토큰을 팝업 페이지에 담지 않는다")
    void missingFrontendOriginDoesNotExposeToken() throws Exception {
        // given
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        new OAuthPopupPage("").writeSuccess(response, "signed-access-token", false);

        // then
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString()).doesNotContain("signed-access-token");
    }
}
