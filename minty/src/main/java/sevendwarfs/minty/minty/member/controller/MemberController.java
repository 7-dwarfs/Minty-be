package sevendwarfs.minty.minty.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.member.dto.InviteeResponse;
import sevendwarfs.minty.minty.member.dto.MemberResponse;
import sevendwarfs.minty.minty.member.dto.ProfileCreateRequest;
import sevendwarfs.minty.minty.member.dto.ProfileCreateResponse;
import sevendwarfs.minty.minty.member.dto.ProfileDetailResponse;
import sevendwarfs.minty.minty.member.dto.ProfileUpdateRequest;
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

    @Operation(summary = "기존 회원 탈퇴 경로", description = "GitHub 재인증이 필요한 탈퇴 시작 API를 사용해야 합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "재인증 필요"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401", description = "인증되지 않았거나 탈퇴한 회원")
    })
    @DeleteMapping("/me")
    public ResponseEntity<Void> withdraw(
            @Parameter(hidden = true) @AuthenticationPrincipal Long memberId) {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @Operation(summary = "내 정보 조회", description = "로그인한 회원의 ID, 이름, 프로필 생성 여부를 조회합니다.")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MemberResponse>> findMe(
            @Parameter(hidden = true) @AuthenticationPrincipal Long memberId) {
        MemberResponse response = memberService.findMe(memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "회의 초대 대상 조회", description = "활성 회원을 이름 또는 이메일로 검색합니다.")
    @GetMapping("/invitees")
    public ResponseEntity<ApiResponse<List<InviteeResponse>>> findInvitees(
            @Parameter(hidden = true) @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) String keyword) {
        List<InviteeResponse> response = memberService.findInvitees(memberId, keyword);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "내 프로필 상세 조회", description = "로그인한 회원의 프로필과 소속·부서 정보를 조회합니다.")
    @GetMapping("/me/profile")
    public ResponseEntity<ApiResponse<ProfileDetailResponse>> findMyProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal Long memberId) {
        ProfileDetailResponse response = memberService.findMyProfile(memberId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "프로필 생성", description = "이름은 필수이며 최대 50자입니다. 제출한 이름으로 저장합니다.")
    @PostMapping("/me/profile")
    public ResponseEntity<ApiResponse<ProfileCreateResponse>> createProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody ProfileCreateRequest request) {
        ProfileCreateResponse response = memberService.createProfile(memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(HttpStatus.CREATED, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "프로필 수정", description = "프로필 항목을 수정합니다. 소속은 변경할 수 없습니다.")
    @PutMapping("/me/profile")
    public ResponseEntity<ApiResponse<ProfileDetailResponse>> updateProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody ProfileUpdateRequest request) {
        ProfileDetailResponse response = memberService.updateProfile(memberId, request);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
