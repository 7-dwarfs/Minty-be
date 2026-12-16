package sevendwarfs.minty.minty.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.member.dto.DepartmentOptionResponse;
import sevendwarfs.minty.minty.member.dto.OrganizationOptionResponse;
import sevendwarfs.minty.minty.member.service.MemberService;

@RestController
@RequestMapping("/api/organizations")
@Tag(name = "Organization", description = "프로필 입력용 소속 및 부서 조회 API")
@RequiredArgsConstructor
public class OrganizationController {

    private final MemberService memberService;

    @Operation(summary = "소속 검색")
    @GetMapping
    public ResponseEntity<ApiResponse<List<OrganizationOptionResponse>>> findOrganizations(
            @RequestParam String keyword) {
        List<OrganizationOptionResponse> response = memberService.findOrganizations(keyword);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }

    @Operation(summary = "소속의 부서 목록 조회 및 검색")
    @GetMapping("/{organizationId}/departments")
    public ResponseEntity<ApiResponse<List<DepartmentOptionResponse>>> findDepartments(
            @PathVariable Long organizationId, @RequestParam(required = false) String keyword) {
        List<DepartmentOptionResponse> response = memberService.findDepartments(organizationId, keyword);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, response, ResponseMessage.SUCCESS));
    }
}
