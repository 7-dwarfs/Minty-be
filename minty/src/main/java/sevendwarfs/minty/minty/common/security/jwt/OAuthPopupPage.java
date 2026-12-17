package sevendwarfs.minty.minty.common.security.jwt;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.http.HttpStatus;

public class OAuthPopupPage {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final String frontendOrigin;

    public OAuthPopupPage(String frontendOrigin) {
        this.frontendOrigin = frontendOrigin;
    }

    public void writeSuccess(HttpServletResponse response, String accessToken, boolean profileCompleted)
            throws IOException {
        write(response, "{type:'MINTY_OAUTH_SUCCESS',accessToken:'" + accessToken
            + "',profileCompleted:" + profileCompleted + "}", "로그인이 완료되었습니다.");
    }

    public void writeFailure(HttpServletResponse response) throws IOException {
        write(response, "{type:'MINTY_OAUTH_FAILURE'}", "로그인에 실패했습니다.");
    }

    public void writeWithdrawal(HttpServletResponse response, String result) throws IOException {
        write(response, "{type:'MINTY_WITHDRAWAL_" + result + "'}",
            "SUCCESS".equals(result) ? "회원 탈퇴가 완료되었습니다." : "회원 탈퇴에 실패했습니다.");
    }

    private void write(HttpServletResponse response, String message, String statusText) throws IOException {
        if (!isValidOrigin(frontendOrigin)) {
            response.sendError(HttpStatus.SERVICE_UNAVAILABLE.value());
            return;
        }

        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String nonce = Base64.getEncoder().encodeToString(bytes);
        response.setStatus(HttpStatus.OK.value());
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cross-Origin-Opener-Policy", "unsafe-none");
        response.setHeader("Content-Security-Policy", "default-src 'none'; script-src 'nonce-" + nonce
            + "'; base-uri 'none'; form-action 'none'");
        response.getWriter().write("<!doctype html><html lang=\"ko\"><meta charset=\"utf-8\">"
            + "<title>GitHub 로그인</title><body><p>" + statusText + " 창을 닫아 주세요.</p>"
            + "<script nonce=\"" + nonce + "\">"
            + "if(window.opener){window.opener.postMessage(" + message + ",'" + frontendOrigin
            + "');window.close();}</script></body></html>");
    }

    private boolean isValidOrigin(String origin) {
        if (origin == null || origin.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(origin);
            return ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                && uri.getHost() != null && uri.getUserInfo() == null
                && (uri.getRawPath() == null || uri.getRawPath().isEmpty())
                && uri.getRawQuery() == null && uri.getRawFragment() == null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
