package sevendwarfs.minty.minty.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.member.dto.MemberResponseDTO;
import sevendwarfs.minty.minty.member.service.MemberService;

/**
 * 회원과 프로필 관련 요청을 받습니다.
 */
@RequestMapping("/api/users")
@RestController
@Tag(name = "Member", description = "회원 및 프로필 관리 API")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "내 정보 조회", description = "로그인한 회원의 ID, 이름, 프로필 생성 여부를 조회합니다.")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MemberResponseDTO>> findMe(
            @Parameter(hidden = true) @AuthenticationPrincipal Long memberId) {
        MemberResponseDTO response = memberService.findMe(memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
