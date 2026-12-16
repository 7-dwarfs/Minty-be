package sevendwarfs.minty.minty.member.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.member.dto.InviteeResponse;
import sevendwarfs.minty.minty.member.dto.MemberResponse;
import sevendwarfs.minty.minty.member.dto.DepartmentOptionResponse;
import sevendwarfs.minty.minty.member.dto.OrganizationOptionResponse;
import sevendwarfs.minty.minty.member.dto.ProfileCreateRequest;
import sevendwarfs.minty.minty.member.dto.ProfileCreateResponse;
import sevendwarfs.minty.minty.member.entity.Department;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.exception.MemberProfileException;
import sevendwarfs.minty.minty.member.repository.DepartmentRepository;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.member.repository.OrganizationRepository;

/**
 * 회원 등록, 프로필 관리, 소속 조회와 초대 대상 검색을 처리합니다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final OrganizationRepository organizationRepository;
    private final DepartmentRepository departmentRepository;

    public MemberResponse findMe(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(member -> member.getStatus() == MemberStatus.ACTIVE && member.getWithdrawnAt() == null)
            .map(MemberResponse::from)
            .orElseThrow(() -> new UsernameNotFoundException("활성 회원을 찾을 수 없습니다."));
    }

    public List<InviteeResponse> findInvitees(Long memberId, String keyword) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim();

        return memberRepository.findInvitees(memberId, MemberStatus.ACTIVE, normalizedKeyword).stream()
            .map(InviteeResponse::from)
            .toList();
    }

    public List<OrganizationOptionResponse> findOrganizations(String keyword) {
        return organizationRepository.findByNameContainingIgnoreCaseOrderByNameAsc(keyword.trim()).stream()
                .map(OrganizationOptionResponse::from).toList();
    }

    public List<DepartmentOptionResponse> findDepartments(Long organizationId, String keyword) {
        if (!organizationRepository.existsById(organizationId)) {
            throw new MemberProfileException(HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND");
        }
        String searchKeyword = keyword == null ? "" : keyword.trim();
        return departmentRepository
                .findByOrganizationIdAndNameContainingIgnoreCaseOrderBySortOrderAscIdAsc(
                        organizationId, searchKeyword)
                .stream().map(DepartmentOptionResponse::from).toList();
    }

    @Transactional
    public ProfileCreateResponse createProfile(Long memberId, ProfileCreateRequest request) {
        if (memberId == null) {
            throw new MemberProfileException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        }
        Member member = memberRepository.findById(memberId)
                .filter(found -> found.getStatus() == MemberStatus.ACTIVE && found.getWithdrawnAt() == null)
                .orElseThrow(() -> new MemberProfileException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND"));
        if (member.isProfileCompleted()) {
            throw new MemberProfileException(HttpStatus.CONFLICT, "PROFILE_ALREADY_COMPLETED");
        }
        Organization organization = organizationRepository.findById(request.getOrganizationId())
                .orElseThrow(() -> new MemberProfileException(HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND"));
        if (member.getOrganization() != null && !member.getOrganization().getId().equals(organization.getId())) {
            throw new MemberProfileException(HttpStatus.CONFLICT, "ORGANIZATION_CHANGE_NOT_ALLOWED");
        }

        Department department = null;
        if (request.getDepartment() != null) {
            department = departmentRepository.findById(request.getDepartment())
                    .orElseThrow(() -> new MemberProfileException(HttpStatus.BAD_REQUEST, "INVALID_DEPARTMENT"));
            if (!department.getOrganization().getId().equals(organization.getId())) {
                throw new MemberProfileException(HttpStatus.BAD_REQUEST, "INVALID_DEPARTMENT");
            }
        }
        member.updateProfile(member.getName(), member.getEmail(), request.getPhone(), organization,
                department, request.getPosition(), member.getNickname());
        return ProfileCreateResponse.from(member);
    }
}
