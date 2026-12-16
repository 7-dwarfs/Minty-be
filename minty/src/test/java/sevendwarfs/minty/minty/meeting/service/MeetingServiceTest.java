package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponseDTO;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRoomRepository;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.notification.service.NotificationService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MeetingServiceTest {

    private static final Long HOST_ID = 1L;
    private static final Long ROOM_ID = 10L;
    private static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 20, 14, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2026, 12, 20, 15, 0);

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingRoomRepository meetingRoomRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private MeetingInvitationService meetingInvitationService;

    @Mock
    private MeetingCreateValidator meetingCreateValidator;

    @Mock
    private PlatformTransactionManager transactionManager;

    @InjectMocks
    private MeetingService meetingService;

    private Member host;
    private MeetingRoom meetingRoom;

    @BeforeEach
    void setUp() {
        host = Member.builder().provider(AuthProvider.KAKAO).providerId("host").name("주최자").build();
        ReflectionTestUtils.setField(host, "id", HOST_ID);

        meetingRoom = MeetingRoom.builder().name("회의실 A").capacity(6).build();
        ReflectionTestUtils.setField(meetingRoom, "id", ROOM_ID);
    }

    @Test
    @DisplayName("올바른 값으로 회의실 회의를 예약하면 회의와 호스트 참여자를 저장한다")
    void createMeeting() {
        MeetingCreateRequestDTO request = roomRequest(4);
        given(memberRepository.findById(HOST_ID)).willReturn(Optional.of(host));
        given(meetingRoomRepository.findById(ROOM_ID)).willReturn(Optional.of(meetingRoom));
        given(meetingRepository.existsOverlappingMeeting(ROOM_ID, START_AT, END_AT, null)).willReturn(false);

        MeetingResponseDTO response = meetingService.createMeeting(request, HOST_ID);

        assertThat(response.getTitle()).isEqualTo("주간 회의");
        assertThat(response.getMeetingRoomId()).isEqualTo(ROOM_ID);
        assertThat(response.getStartAt()).isEqualTo(START_AT);
        verify(meetingRepository).save(any(Meeting.class));
        verify(meetingParticipantRepository).save(any(MeetingParticipant.class));
    }

    @Test
    @DisplayName("종료 시각이 시작 시각보다 늦지 않으면 400을 반환한다")
    void rejectsInvalidTime() {
        MeetingCreateRequestDTO request = roomRequest(4);
        request.setEndAt(START_AT);

        assertRequestError(request, MeetingErrorCode.MEETING_INVALID_TIME);
    }

    @Test
    @DisplayName("회의실과 외부 장소를 함께 보내면 400을 반환한다")
    void rejectsBothPlaces() {
        MeetingCreateRequestDTO request = roomRequest(4);
        request.setLocation("강남역 스터디카페");

        assertRequestError(request, MeetingErrorCode.MEETING_INVALID_PLACE);
    }

    @Test
    @DisplayName("회의실과 외부 장소를 모두 보내지 않으면 400을 반환한다")
    void rejectsNoPlace() {
        MeetingCreateRequestDTO request = roomRequest(4);
        request.setMeetingRoomId(null);

        assertRequestError(request, MeetingErrorCode.MEETING_INVALID_PLACE);
    }

    @Test
    @DisplayName("최대 인원이 회의실 수용 인원보다 많으면 400을 반환한다")
    void rejectsOverCapacity() {
        MeetingCreateRequestDTO request = roomRequest(7);
        given(memberRepository.findById(HOST_ID)).willReturn(Optional.of(host));
        given(meetingRoomRepository.findById(ROOM_ID)).willReturn(Optional.of(meetingRoom));

        assertRequestError(request, MeetingErrorCode.MEETING_EXCEEDS_ROOM_CAPACITY);
    }

    @Test
    @DisplayName("같은 회의실에 시간이 겹치는 회의가 있으면 409를 반환한다")
    void rejectsRoomTimeConflict() {
        MeetingCreateRequestDTO request = roomRequest(4);
        given(memberRepository.findById(HOST_ID)).willReturn(Optional.of(host));
        given(meetingRoomRepository.findById(ROOM_ID)).willReturn(Optional.of(meetingRoom));
        given(meetingRepository.existsOverlappingMeeting(ROOM_ID, START_AT, END_AT, null)).willReturn(true);

        assertRequestError(request, MeetingErrorCode.MEETING_ROOM_TIME_CONFLICT);
    }

    private MeetingCreateRequestDTO roomRequest(int maxParticipants) {
        MeetingCreateRequestDTO request = new MeetingCreateRequestDTO();
        request.setMeetingRoomId(ROOM_ID);
        request.setTitle("주간 회의");
        request.setStartAt(START_AT);
        request.setEndAt(END_AT);
        request.setMaxParticipants(maxParticipants);
        return request;
    }

    // 예외의 상태와 문구가 에러 코드와 같고, 회의를 저장하지 않았는지 확인한다
    private void assertRequestError(MeetingCreateRequestDTO request, MeetingErrorCode errorCode) {
        assertThatThrownBy(() -> meetingService.createMeeting(request, HOST_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(errorCode.getStatus());
                assertThat(exception.getReason()).isEqualTo(errorCode.getMessage());
            });
        verify(meetingRepository, never()).save(any(Meeting.class));
    }
}
