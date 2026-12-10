package sevendwarfs.minty.minty.member.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원과 프로필 관련 요청을 받습니다.
 */
@RequestMapping("/api/members")
@RestController
@Tag(name = "Member", description = "회원 및 프로필 관리 API")
@RequiredArgsConstructor
public class MemberController {
}
