package sevendwarfs.minty.minty.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * OAuth 인증과 토큰 갱신 요청을 받습니다.
 */
@RequestMapping("/api/auth")
@RestController
@Tag(name = "Auth", description = "OAuth 인증 및 토큰 관리 API")
@RequiredArgsConstructor
public class AuthController {

    @Operation(summary = "로그아웃", description = "인증된 사용자의 로그아웃 요청을 처리합니다.")
    @ApiResponse(responseCode = "204", description = "로그아웃 성공")
    @ApiResponse(responseCode = "401", description = "인증되지 않은 요청")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }
}
