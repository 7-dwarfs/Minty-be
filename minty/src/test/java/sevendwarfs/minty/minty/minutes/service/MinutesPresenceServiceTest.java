package sevendwarfs.minty.minty.minutes.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.dto.MinutesPresenceRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.PresenceDTO;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesStateView;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.withId;

@ExtendWith(MockitoExtension.class)
class MinutesPresenceServiceTest {

    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 15, 16, 0);

    @Mock
    private MinutesAccessService accessService;
    @Mock
    private MinutesRepository minutesRepository;

    private MinutesPresenceStore store;
    private MinutesPresenceService service;
    private TestClock clock;
    private Meeting meeting;
    private MeetingParticipant host;
    private MeetingParticipant guest;
    private MeetingParticipant pending;
    private MeetingParticipant withdrawn;

    @BeforeEach
    void setUp() {
        clock = new TestClock();
        store = new MinutesPresenceStore(clock);
        service = new MinutesPresenceService(accessService, minutesRepository, store);
        Member hostMember = withId(member("host", "홍길동", null, MemberStatus.ACTIVE), 1L);
        Member guestMember = withId(member("guest", "김철수", null, MemberStatus.ACTIVE), 2L);
        Member pendingMember = withId(member("pending", "박초대", null, MemberStatus.ACTIVE), 3L);
        Member withdrawnMember = withId(member("gone", "이탈퇴", null, MemberStatus.WITHDRAWN), 4L);
        meeting = withId(meeting(hostMember, null, MeetingStatus.ENDED), 10L);
        host = withId(participant(meeting, hostMember, ParticipantRole.HOST, InviteStatus.ACCEPTED), 100L);
        guest = withId(participant(meeting, guestMember, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 101L);
        pending = withId(participant(meeting, pendingMember, ParticipantRole.ATTENDEE, InviteStatus.PENDING),
                102L);
        withdrawn = withId(participant(meeting, withdrawnMember, ParticipantRole.ATTENDEE,
                InviteStatus.ACCEPTED), 103L);
        allowAccess(1L, host);
        allowAccess(2L, guest);
        lenient().when(minutesRepository.findStateByMeetingId(10L))
                .thenReturn(Optional.of(new MinutesStateView(MinutesStatus.COMPLETED, null)));
    }

    @Test
    @DisplayName("두 참여자가 서로 위치를 옮기고 떠나는 흐름을 이름과 함께 돌려준다")
    void twoParticipantsMovingAndLeaving() {
        // when & then
        assertThat(heartbeat(1L, "a-tab", 3, 0)).isEmpty();
        assertThat(heartbeat(2L, "b-tab", 3, 5)).containsExactly(new PresenceDTO(100L, "홍길동", 3, 0));
        assertThat(heartbeat(1L, "a-tab", 3, 2)).containsExactly(new PresenceDTO(101L, "김철수", 3, 5));
        assertThat(heartbeat(2L, "b-tab", 3, 7)).containsExactly(new PresenceDTO(100L, "홍길동", 3, 2));
        assertThat(heartbeat(1L, "a-tab", 3, null)).containsExactly(new PresenceDTO(101L, "김철수", 3, 7));
        assertThat(heartbeat(2L, "b-tab", 3, 7)).isEmpty();
    }

    @Test
    @DisplayName("상대의 버전이 달라도 존재와 버전을 그대로 알린다")
    void staleVersionStillReported() {
        // given
        heartbeat(1L, "a-tab", 2, 4);

        // when & then
        assertThat(heartbeat(2L, "b-tab", 3, 4)).containsExactly(new PresenceDTO(100L, "홍길동", 2, 4));
    }

    @Test
    @DisplayName("본인의 다른 탭은 응답에서 빠진다")
    void excludesSelfAcrossTabs() {
        // given
        heartbeat(2L, "tab-1", 3, 1);

        // when & then
        assertThat(heartbeat(2L, "tab-2", 3, 2)).isEmpty();
    }

    @Test
    @DisplayName("10초 동안 알리지 않으면 응답에서 사라진다")
    void expires() {
        // given
        heartbeat(1L, "a-tab", 3, 0);
        clock.advance(Duration.ofSeconds(10));

        // when & then
        assertThat(heartbeat(2L, "b-tab", 3, 1)).isEmpty();
    }

    @Test
    @DisplayName("열람 권한을 잃은 참여자의 기록은 응답에 나오지 않는다")
    void excludesRevokedParticipants() {
        // given
        store.put(10L, 3L, "p-tab", 3, 1);
        store.put(10L, 4L, "w-tab", 3, 2);
        store.put(10L, 99L, "x-tab", 3, 3);

        // when & then
        assertThat(heartbeat(2L, "b-tab", 3, 0)).isEmpty();
    }

    @Test
    @DisplayName("권한이 없거나 회의가 없으면 기록하지 않고 예외를 그대로 던진다")
    void accessErrors() {
        // given
        given(accessService.findAccessibleMeeting(10L, 9L))
                .willThrow(new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED));
        given(accessService.findAccessibleMeeting(11L, 1L))
                .willThrow(new MinutesException(MinutesErrorCode.MEETING_NOT_FOUND));

        // when & then
        assertThatThrownBy(() -> service.heartbeat(10L, 9L, request("x-tab", 3, 1)))
                .isInstanceOfSatisfying(MinutesException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MinutesErrorCode.MEETING_ACCESS_DENIED));
        assertThatThrownBy(() -> service.heartbeat(11L, 1L, request("x-tab", 3, 1)))
                .isInstanceOfSatisfying(MinutesException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MinutesErrorCode.MEETING_NOT_FOUND));
        assertThat(store.meetingCount()).isZero();
        verifyNoInteractions(minutesRepository);
    }

    @Test
    @DisplayName("회의록이 없거나 아직 생성 중이거나 배포됐으면 기록하지 않는다")
    void minutesStateErrors() {
        // given
        given(minutesRepository.findStateByMeetingId(10L)).willReturn(Optional.empty(),
                Optional.of(new MinutesStateView(MinutesStatus.PENDING, null)),
                Optional.of(new MinutesStateView(MinutesStatus.COMPLETED, PUBLISHED_AT)));

        // when & then
        assertError(MinutesErrorCode.MINUTES_NOT_FOUND);
        assertError(MinutesErrorCode.MINUTES_NOT_READY);
        assertError(MinutesErrorCode.MINUTES_PUBLISHED);
        assertThat(store.meetingCount()).isZero();
    }

    @Test
    @DisplayName("회의록 본문을 읽거나 저장하지 않고 상태 조회만 한다")
    void doesNotMutateMinutes() {
        // when
        heartbeat(1L, "a-tab", 3, 1);
        heartbeat(1L, "a-tab", 3, null);

        // then
        verify(minutesRepository, times(2)).findStateByMeetingId(10L);
        verifyNoMoreInteractions(minutesRepository);
    }

    private void assertError(MinutesErrorCode code) {
        assertThatThrownBy(() -> service.heartbeat(10L, 1L, request("a-tab", 3, 1)))
                .isInstanceOfSatisfying(MinutesException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private List<PresenceDTO> heartbeat(Long memberId, String sessionId, int version, Integer blockIndex) {
        return service.heartbeat(10L, memberId, request(sessionId, version, blockIndex));
    }

    private MinutesPresenceRequestDTO request(String sessionId, int version, Integer blockIndex) {
        MinutesPresenceRequestDTO request = new MinutesPresenceRequestDTO();
        request.setSessionId(sessionId);
        request.setVersion(version);
        request.setBlockIndex(blockIndex);
        return request;
    }

    private void allowAccess(Long memberId, MeetingParticipant login) {
        lenient().when(accessService.findAccessibleMeeting(10L, memberId)).thenReturn(
                new AccessibleMeeting(meeting, List.of(host, guest, pending, withdrawn), login));
    }

    private static final class TestClock extends Clock {

        private Instant now = Instant.parse("2026-12-15T05:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Seoul");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
