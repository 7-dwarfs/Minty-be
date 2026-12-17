package sevendwarfs.minty.minty.meeting.service;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MeetingStatusSchedulerTest {

    @Autowired
    private MeetingStatusScheduler meetingStatusScheduler;

    @Autowired
    private EntityManager entityManager;

    private Member host;

    @BeforeEach
    void setUp() {
        host = Member.builder().provider(AuthProvider.KAKAO).providerId("status-host").name("주최자").build();
        entityManager.persist(host);
    }

    // 시작·종료는 지금부터 몇 분 뒤인지(음수는 지난 시각)로 적는다
    @ParameterizedTest(name = "{0}, 시작 {1}분, 종료 {2}분, 방송 시작 {3} -> {4}")
    @CsvSource({
        "SCHEDULED, 10, 70, false, SCHEDULED",
        "SCHEDULED, -1, 59, false, IN_PROGRESS",
        "SCHEDULED, -1, 59, true, IN_PROGRESS",
        "SCHEDULED, -70, -10, false, ENDED",
        "SCHEDULED, -70, -10, true, IN_PROGRESS",
        "IN_PROGRESS, -1, 59, false, IN_PROGRESS",
        "IN_PROGRESS, -70, -10, false, ENDED",
        "IN_PROGRESS, -70, -10, true, IN_PROGRESS",
        "CANCELED, -1, 59, false, CANCELED",
        "CANCELED, -70, -10, false, CANCELED",
        "ENDED, -1, 59, true, ENDED"
    })
    @DisplayName("시작·종료 시각과 방송 시작 여부에 따라 회의 상태를 바꾼다")
    void updateMeetingStatuses(MeetingStatus before, long startMinutes, long endMinutes, boolean broadcastStarted,
                               MeetingStatus after) {
        // given
        LocalDateTime now = LocalDateTime.now();
        Meeting meeting = Meeting.builder().host(host).title("회의").location("외부 장소").maxParticipants(4)
            .startAt(now.plusMinutes(startMinutes)).endAt(now.plusMinutes(endMinutes)).build();
        ReflectionTestUtils.setField(meeting, "status", before);
        if (broadcastStarted) {
            ReflectionTestUtils.setField(meeting, "broadcastStartedAt", now.plusMinutes(startMinutes));
        }
        entityManager.persist(meeting);
        entityManager.flush();
        entityManager.clear();

        // when
        meetingStatusScheduler.updateMeetingStatuses();

        // then
        assertThat(entityManager.find(Meeting.class, meeting.getId()).getStatus()).isEqualTo(after);
    }
}
