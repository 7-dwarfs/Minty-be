package sevendwarfs.minty.minty.auth.controller;

import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.auth.service.GitHubWithdrawalService;

@RestController
@RequestMapping("/api/auth/withdrawal")
@RequiredArgsConstructor
public class GitHubWithdrawalController {
    private final GitHubWithdrawalService withdrawalService;

    @PostMapping("/github")
    public ResponseEntity<WithdrawalStartResponse> start(@AuthenticationPrincipal Long memberId) {
        URI authorizationUrl = withdrawalService.start(memberId);
        return ResponseEntity.ok(new WithdrawalStartResponse(authorizationUrl.toString()));
    }

    public record WithdrawalStartResponse(String authorizationUrl) { }
}
