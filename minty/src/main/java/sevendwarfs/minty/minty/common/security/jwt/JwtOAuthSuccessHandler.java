package sevendwarfs.minty.minty.common.security.jwt;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import sevendwarfs.minty.minty.auth.service.AuthService.GitHubOAuth2User;

@RequiredArgsConstructor
public class JwtOAuthSuccessHandler implements AuthenticationSuccessHandler {

    private final JwtTokenProvider jwtTokenProvider;
    private final OAuthPopupPage popupPage;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        if (!(authentication.getPrincipal() instanceof GitHubOAuth2User user)) {
            popupPage.writeFailure(response);
            return;
        }

        String accessToken = jwtTokenProvider.createAccessToken(user.getMemberId());
        popupPage.writeSuccess(response, accessToken, user.isProfileCompleted());
    }
}
