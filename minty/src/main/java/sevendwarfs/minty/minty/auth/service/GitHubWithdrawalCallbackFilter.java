package sevendwarfs.minty.minty.auth.service;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;
import sevendwarfs.minty.minty.auth.service.GitHubWithdrawalService.WithdrawalException;
import sevendwarfs.minty.minty.common.security.jwt.OAuthPopupPage;

public class GitHubWithdrawalCallbackFilter extends OncePerRequestFilter {
    private final GitHubWithdrawalService withdrawalService;
    private final OAuthPopupPage popupPage;

    public GitHubWithdrawalCallbackFilter(GitHubWithdrawalService withdrawalService, OAuthPopupPage popupPage) {
        this.withdrawalService = withdrawalService;
        this.popupPage = popupPage;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        String state = request.getParameter("state");
        if (!request.getRequestURI().equals("/login/oauth2/code/github")
            || !withdrawalService.isWithdrawalState(state)) {
            chain.doFilter(request, response);
            return;
        }
        String result = "SUCCESS";
        try {
            withdrawalService.complete(state, request.getParameter("code"), request.getParameter("error"));
        } catch (WithdrawalException exception) {
            result = exception.getMessage();
        }
        popupPage.writeWithdrawal(response, result);
    }
}
