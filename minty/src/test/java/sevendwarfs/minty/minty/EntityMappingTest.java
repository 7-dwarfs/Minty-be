package sevendwarfs.minty.minty;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.EventColor;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EntityMappingTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("회원·회의·참여자·회의록을 저장하면 기본값과 생성·수정 시각이 채워진다")
    void persistDefaults() {
        // given
        Member host = Member.builder().provider(AuthProvider.KAKAO).providerId("kakao-1").name("홍길동").build();
        LocalDateTime startAt = LocalDateTime.of(2026, 12, 15, 14, 0);
        Meeting meeting = Meeting.builder().host(host).title("주간 회의").location("외부 장소")
                .maxParticipants(5).startAt(startAt).endAt(startAt.plusHours(1)).build();
        MeetingParticipant participant = MeetingParticipant.builder().meeting(meeting).member(host)
                .role(ParticipantRole.HOST).inviteStatus(InviteStatus.ACCEPTED).build();
        Minutes minutes = Minutes.builder().meeting(meeting).build();

        // when
        entityManager.persist(host);
        entityManager.persist(meeting);
        entityManager.persist(participant);
        entityManager.persist(minutes);
        entityManager.flush();
        entityManager.clear();
        Member storedHost = entityManager.find(Member.class, host.getId());
        Meeting storedMeeting = entityManager.find(Meeting.class, meeting.getId());
        Minutes storedMinutes = entityManager.find(Minutes.class, minutes.getId());

        // then
        assertThat(storedHost.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(storedHost.isProfileCompleted()).isFalse();
        assertThat(storedHost.getCreatedAt()).isNotNull();
        assertThat(storedHost.getUpdatedAt()).isNotNull();
        assertThat(storedMeeting.getStatus()).isEqualTo(MeetingStatus.SCHEDULED);
        assertThat(storedMeeting.getEventColor()).isEqualTo(EventColor.GRAY);
        assertThat(storedMeeting.getHost().getId()).isEqualTo(host.getId());
        assertThat(storedMinutes.getStatus()).isEqualTo(MinutesStatus.PENDING);
        assertThat(storedMinutes.getVersion()).isZero();
        assertThat(storedMinutes.getMeeting().getId()).isEqualTo(meeting.getId());
    }
}
