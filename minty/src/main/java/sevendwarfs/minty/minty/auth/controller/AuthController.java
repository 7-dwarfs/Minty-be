package sevendwarfs.minty.minty.auth.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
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
}
