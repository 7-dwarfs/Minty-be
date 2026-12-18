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
import sevendwarfs.minty.minty.broadcast.service.BroadcastRoomManagingService;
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

    @Autowired
    private BroadcastRoomManagingService broadcastRoomManagingService;

    private Member host;

    @BeforeEach
    void setUp() {
        host = Member.builder().provider(AuthProvider.KAKAO).providerId("status-host").name("주최자").build();
        entityManager.persist(host);
    }

    // 시작·종료는 지금부터 몇 분 뒤인지(음수는 지난 시각)로 적는다
    // 회의실 있음은 회의실에 참석자가 있는 상태(서버 메모리에 회의실이 있음)다
    @ParameterizedTest(name = "{0}, 시작 {1}분, 종료 {2}분, 방송 시작 {3}, 회의실 있음 {4} -> {5}")
    @CsvSource({
        "SCHEDULED, 10, 70, false, false, SCHEDULED",
        "SCHEDULED, -1, 59, false, false, IN_PROGRESS",
        "SCHEDULED, -70, -10, false, false, ENDED",
        "IN_PROGRESS, -1, 59, false, false, IN_PROGRESS",
        "IN_PROGRESS, -70, -10, false, false, ENDED",
        "SCHEDULED, -1, 59, true, true, IN_PROGRESS",
        "IN_PROGRESS, -10, 50, true, true, IN_PROGRESS",
        "IN_PROGRESS, -10, 50, true, false, ENDED",
        "IN_PROGRESS, -70, -10, true, true, IN_PROGRESS",
        "IN_PROGRESS, -70, -10, true, false, ENDED",
        "CANCELED, -1, 59, false, false, CANCELED",
        "CANCELED, -70, -10, false, false, CANCELED",
        "ENDED, -1, 59, true, false, ENDED"
    })
    @DisplayName("시작·종료 시각, 방송 시작 여부와 회의실 참석자 여부에 따라 회의 상태를 바꾼다")
    void updateMeetingStatuses(MeetingStatus before, long startMinutes, long endMinutes, boolean broadcastStarted,
                               boolean roomOpen, MeetingStatus after) {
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
        if (roomOpen) {
            broadcastRoomManagingService.createRoom(meeting.getId(), "status-host-peer-" + meeting.getId());
        }

        try {
            // when
            meetingStatusScheduler.updateMeetingStatuses();

            // then
            assertThat(entityManager.find(Meeting.class, meeting.getId()).getStatus()).isEqualTo(after);
        } finally {
            // 회의실은 서버 메모리에 남으므로 다른 테스트에 영향을 주지 않게 지운다
            broadcastRoomManagingService.removeRoom(meeting.getId());
        }
    }
}
