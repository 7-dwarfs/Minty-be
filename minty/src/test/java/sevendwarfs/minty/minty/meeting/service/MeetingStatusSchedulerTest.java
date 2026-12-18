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
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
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

    @Autowired
    private MeetingRepository meetingRepository;

    private Member host;

    @BeforeEach
    void setUp() {
        host = Member.builder().provider(AuthProvider.KAKAO).providerId("status-host").name("주최자").build();
        entityManager.persist(host);
    }

    // 시작·종료는 지금부터 몇 분 뒤인지(음수는 지난 시각)로 적는다
    // 방송을 시작하고 종료 시각이 지난 회의는 실행 시각(자정 전후)에 따라 결과가 달라지므로
    // 시각을 직접 넣는 endAbandonedMeetings 테스트에서 확인한다.
    @ParameterizedTest(name = "{0}, 시작 {1}분, 종료 {2}분, 방송 시작 {3} -> {4}")
    @CsvSource({
        "SCHEDULED, 10, 70, false, SCHEDULED",
        "SCHEDULED, -1, 59, false, IN_PROGRESS",
        "SCHEDULED, -1, 59, true, IN_PROGRESS",
        "SCHEDULED, -70, -10, false, ENDED",
        "IN_PROGRESS, -1, 59, false, IN_PROGRESS",
        "IN_PROGRESS, -70, -10, false, ENDED",
        "IN_PROGRESS, -130, -70, true, ENDED",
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

    // 회의 종료 시각과 실행 시각을 직접 넣어, 실행하는 날짜·시각과 상관없이 같은 결과를 확인한다
    @ParameterizedTest(name = "종료 {0}, 실행 {1}, 방송 시작 {2}, 방송 종료 {3} -> {4}")
    @CsvSource({
        "2026-12-16T14:00, 2026-12-16T14:59, true, false, IN_PROGRESS",
        "2026-12-16T14:00, 2026-12-16T15:00, true, false, ENDED",
        "2026-12-16T23:30, 2026-12-16T23:59, true, false, IN_PROGRESS",
        "2026-12-16T23:30, 2026-12-17T00:00, true, false, ENDED",
        "2026-12-16T14:00, 2026-12-17T10:00, true, true, IN_PROGRESS",
        "2026-12-16T14:00, 2026-12-17T10:00, false, false, IN_PROGRESS"
    })
    @DisplayName("방송을 시작하고 끝내지 않은 회의는 종료 1시간 뒤와 회의 날짜 자정 중 먼저 오는 때에 종료한다")
    void endAbandonedMeetings(LocalDateTime endAt, LocalDateTime now, boolean broadcastStarted,
                              boolean broadcastEnded, MeetingStatus after) {
        // given
        Meeting meeting = Meeting.builder().host(host).title("회의").location("외부 장소").maxParticipants(4)
            .startAt(endAt.minusHours(1)).endAt(endAt).build();
        ReflectionTestUtils.setField(meeting, "status", MeetingStatus.IN_PROGRESS);
        if (broadcastStarted) {
            ReflectionTestUtils.setField(meeting, "broadcastStartedAt", endAt.minusHours(1));
        }
        if (broadcastEnded) {
            ReflectionTestUtils.setField(meeting, "broadcastEndedAt", endAt);
        }
        entityManager.persist(meeting);
        entityManager.flush();
        entityManager.clear();

        // when
        meetingRepository.endAbandonedMeetings(now.minusHours(1), now.toLocalDate().atStartOfDay());
        entityManager.clear();

        // then
        assertThat(entityManager.find(Meeting.class, meeting.getId()).getStatus()).isEqualTo(after);
    }
}
