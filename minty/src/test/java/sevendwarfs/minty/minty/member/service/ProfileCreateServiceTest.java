package sevendwarfs.minty.minty.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sevendwarfs.minty.minty.member.dto.ProfileCreateRequest;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.exception.MemberProfileException;
import sevendwarfs.minty.minty.member.repository.DepartmentRepository;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.member.repository.OrganizationRepository;

@ExtendWith(MockitoExtension.class)
class ProfileCreateServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @InjectMocks
    private MemberService memberService;

    @Test
    @DisplayName("유효한 요청은 제출한 이름을 저장하고 기존 이메일을 유지하며 프로필을 완료한다")
    void createsProfile() {
        // given
        Member member = newMember();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(2L);
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(organizationRepository.findById(2L)).thenReturn(Optional.of(organization));
        ProfileCreateRequest request = request(2L);

        // when
        var response = memberService.createProfile(1L, request);

        // then
        assertThat(member.getName()).isEqualTo("새 이름");
        assertThat(member.getEmail()).isEqualTo("mint@example.com");
        assertThat(member.getPhone()).isEqualTo("01012345678");
        assertThat(member.isProfileCompleted()).isTrue();
        assertThat(response.isProfileCompleted()).isTrue();
        assertThat(response.getOrganizationId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("OAuth 이름과 이메일이 없어도 제출한 이름으로 프로필을 완료한다")
    void createsProfileWithoutNameAndEmail() {
        // given
        Member member = Member.builder().provider(AuthProvider.GITHUB).providerId("456").build();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(2L);
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(organizationRepository.findById(2L)).thenReturn(Optional.of(organization));

        // when
        var response = memberService.createProfile(1L, request(2L));

        // then
        assertThat(member.getPhone()).isEqualTo("01012345678");
        assertThat(member.getOrganization()).isSameAs(organization);
        assertThat(member.getName()).isEqualTo("새 이름");
        assertThat(member.getEmail()).isNull();
        assertThat(member.isProfileCompleted()).isTrue();
        assertThat(response.isProfileCompleted()).isTrue();
    }

    @Test
    @DisplayName("없는 소속을 요청하면 회원 정보와 완료 상태를 바꾸지 않는다")
    void rejectsUnknownOrganizationWithoutMutation() {
        // given
        Member member = newMember();
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(organizationRepository.findById(2L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> memberService.createProfile(1L, request(2L)))
                .isInstanceOf(MemberProfileException.class)
                .extracting("code").isEqualTo("ORGANIZATION_NOT_FOUND");
        assertThat(member.getPhone()).isNull();
        assertThat(member.getOrganization()).isNull();
        assertThat(member.isProfileCompleted()).isFalse();
    }

    private Member newMember() {
        return Member.builder().provider(AuthProvider.GITHUB).providerId("123")
                .name("민트").email("mint@example.com").build();
    }

    private ProfileCreateRequest request(Long organizationId) {
        ProfileCreateRequest request = new ProfileCreateRequest();
        request.setName("새 이름");
        request.setPhone("01012345678");
        request.setOrganizationId(organizationId);
        return request;
    }
}
