package sevendwarfs.minty.minty.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private Member member;

    @InjectMocks
    private MemberService memberService;

    @Test
    @DisplayName("활성 회원의 이름과 프로필 완료 여부를 저장된 값으로 반환한다")
    void findsCompletedProfile() {
        // given
        when(memberRepository.findById(7L)).thenReturn(Optional.of(member));
        when(member.getStatus()).thenReturn(MemberStatus.ACTIVE);
        when(member.getId()).thenReturn(7L);
        when(member.getName()).thenReturn("민트");
        when(member.isProfileCompleted()).thenReturn(true);

        // when
        var response = memberService.findMe(7L);

        // then
        assertThat(response.getId()).isEqualTo(7L);
        assertThat(response.getName()).isEqualTo("민트");
        assertThat(response.isProfileCompleted()).isTrue();
    }

    @Test
    @DisplayName("탈퇴 상태인 회원의 정보는 반환하지 않는다")
    void rejectsWithdrawnMember() {
        // given
        when(memberRepository.findById(7L)).thenReturn(Optional.of(member));
        when(member.getStatus()).thenReturn(MemberStatus.WITHDRAWN);

        // when & then
        assertThatThrownBy(() -> memberService.findMe(7L)).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    @DisplayName("활성 상태여도 탈퇴 시각이 있으면 조회를 거부한다")
    void rejectsWithdrawalTime() {
        // given
        when(memberRepository.findById(7L)).thenReturn(Optional.of(member));
        when(member.getStatus()).thenReturn(MemberStatus.ACTIVE);
        when(member.getWithdrawnAt()).thenReturn(LocalDateTime.now());

        // when & then
        assertThatThrownBy(() -> memberService.findMe(7L)).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    @DisplayName("초대 대상 회원을 응답 형식으로 변환해 반환한다")
    void findsInvitees() {
        // given
        when(memberRepository.findInvitees(7L, MemberStatus.ACTIVE, "민트")).thenReturn(List.of(member));
        when(member.getId()).thenReturn(8L);
        when(member.getName()).thenReturn("민트팀원");
        when(member.getEmail()).thenReturn("mint@example.com");
        when(member.getJobTitle()).thenReturn("매니저");
        when(member.getProfileImageUrl()).thenReturn("https://example.com/profile.png");

        // when
        var responses = memberService.findInvitees(7L, "  민트  ");

        // then
        assertThat(responses).hasSize(1);
        assertThat(responses.getFirst().getMemberId()).isEqualTo(8L);
        assertThat(responses.getFirst().getName()).isEqualTo("민트팀원");
        assertThat(responses.getFirst().getEmail()).isEqualTo("mint@example.com");
        assertThat(responses.getFirst().getDepartmentName()).isNull();
        assertThat(responses.getFirst().getJobTitle()).isEqualTo("매니저");
        assertThat(responses.getFirst().getProfileImageUrl()).isEqualTo("https://example.com/profile.png");
    }

    @Test
    @DisplayName("검색어가 없으면 전체 초대 대상을 조회한다")
    void findsAllInviteesWithoutKeyword() {
        // given
        when(memberRepository.findInvitees(7L, MemberStatus.ACTIVE, "")).thenReturn(List.of());

        // when
        var responses = memberService.findInvitees(7L, null);

        // then
        assertThat(responses).isEmpty();
        verify(memberRepository).findInvitees(7L, MemberStatus.ACTIVE, "");
    }
}
