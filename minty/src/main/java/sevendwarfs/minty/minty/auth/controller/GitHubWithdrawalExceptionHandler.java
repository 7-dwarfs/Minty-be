package sevendwarfs.minty.minty.auth.controller;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import sevendwarfs.minty.minty.auth.service.GitHubWithdrawalService.WithdrawalException;

@RestControllerAdvice(assignableTypes = GitHubWithdrawalController.class)
public class GitHubWithdrawalExceptionHandler {
    @ExceptionHandler(WithdrawalException.class)
    public ResponseEntity<Map<String, String>> handle(WithdrawalException exception) {
        HttpStatus status = switch (exception.getMessage()) {
            case "UNAUTHORIZED" -> HttpStatus.UNAUTHORIZED;
            case "MEMBER_NOT_FOUND" -> HttpStatus.NOT_FOUND;
            case "UNSUPPORTED_PROVIDER" -> HttpStatus.CONFLICT;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        return ResponseEntity.status(status).body(Map.of("error", exception.getMessage()));
    }
}
