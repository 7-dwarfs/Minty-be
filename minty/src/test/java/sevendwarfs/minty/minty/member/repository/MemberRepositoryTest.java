package sevendwarfs.minty.minty.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberRepositoryTest {

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("이름과 이메일로 활성 회원을 검색하고 본인과 탈퇴 회원을 제외한다")
    void findsInviteesByNameOrEmail() {
        // given
        Member requester = saveMember("requester", "요청자", "requester@example.com");
        Member nameMatch = saveMember("name-match", "민트팀원", "member@example.com");
        Member emailMatch = saveMember("email-match", "다른팀원", "mint@example.com");
        Member withdrawnMatch = saveMember("withdrawn-match", "민트탈퇴", "withdrawn@example.com");
        entityManager.createQuery("update Member member set member.status = :status where member.id = :memberId")
            .setParameter("status", MemberStatus.WITHDRAWN)
            .setParameter("memberId", withdrawnMatch.getId())
            .executeUpdate();
        entityManager.clear();

        // when
        var invitees = memberRepository.findInvitees(requester.getId(), MemberStatus.ACTIVE, "mint");
        var koreanInvitees = memberRepository.findInvitees(requester.getId(), MemberStatus.ACTIVE, "민트");
        var allInvitees = memberRepository.findInvitees(requester.getId(), MemberStatus.ACTIVE, "");

        // then
        assertThat(invitees).extracting(Member::getId).containsExactly(emailMatch.getId());
        assertThat(koreanInvitees).extracting(Member::getId).containsExactly(nameMatch.getId());
        assertThat(allInvitees).extracting(Member::getId)
            .containsExactlyInAnyOrder(nameMatch.getId(), emailMatch.getId());
    }

    private Member saveMember(String providerId, String name, String email) {
        return memberRepository.save(Member.builder()
            .provider(AuthProvider.GITHUB)
            .providerId(providerId)
            .name(name)
            .email(email)
            .build());
    }
}
