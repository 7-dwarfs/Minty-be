package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingDetailResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantConflictRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantConflictResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingUpdateRequestDTO;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRoomRepository;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.notification.entity.NotificationType;
import sevendwarfs.minty.minty.notification.service.NotificationService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class MeetingServiceTest {

    private static final Long HOST_ID = 1L;
    private static final Long ROOM_ID = 10L;
    private static final Long OTHER_ROOM_ID = 11L;
    private static final Long MEETING_ID = 100L;
    private static final Long INVITEE_ID = 2L;
    private static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 20, 14, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2026, 12, 20, 15, 0);
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 16, 9, 30);
    private static final String PAST_START_REASON = "회의 시작 시각은 현재 시각보다 빠를 수 없습니다.";
    private static final String ROOM_ORGANIZATION_REASON = "호스트의 소속과 회의실의 소속이 다릅니다.";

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

    @Test
    @DisplayName("주최자나 참여자에게 시간이 겹치는 회의가 있으면 409를 반환하고 저장하지 않는다")
    void rejectsParticipantTimeConflict() {
        // given
        MeetingCreateRequestDTO request = roomRequest(4);
        request.setParticipantIds(List.of(INVITEE_ID));
        given(memberRepository.findById(HOST_ID)).willReturn(Optional.of(host));
        given(meetingRoomRepository.findById(ROOM_ID)).willReturn(Optional.of(meetingRoom));
        givenConflicts(Set.of(HOST_ID, INVITEE_ID), List.of(member(INVITEE_ID, "참여자")));

        // when & then
        assertRequestError(request, MeetingErrorCode.MEETING_PARTICIPANT_TIME_CONFLICT);
        verify(meetingParticipantRepository, never()).save(any());
        verifyNoInteractions(meetingInvitationService, notificationService);
    }

    @Test
    @DisplayName("일정 중복을 조회하면 겹치는 회원의 ID와 이름을 반환한다")
    void findParticipantConflicts() {
        // given
        givenConflicts(Set.of(HOST_ID, INVITEE_ID), List.of(host, member(INVITEE_ID, "참여자")));

        // when
        List<MeetingParticipantConflictResponseDTO> response =
            meetingService.findParticipantConflicts(conflictRequest(END_AT, List.of(INVITEE_ID)), HOST_ID);

        // then
        assertThat(response)
            .extracting(MeetingParticipantConflictResponseDTO::getMemberId,
                MeetingParticipantConflictResponseDTO::getName)
            .containsExactly(tuple(HOST_ID, "주최자"), tuple(INVITEE_ID, "참여자"));
    }

    @Test
    @DisplayName("참여자를 보내지 않고 일정 중복을 조회하면 로그인 회원만 확인한다")
    void findParticipantConflictsWithoutMemberIds() {
        // given
        givenConflicts(Set.of(HOST_ID), List.of(host));

        // when & then
        assertThat(meetingService.findParticipantConflicts(conflictRequest(END_AT, null), HOST_ID)).hasSize(1);
    }

    @Test
    @DisplayName("일정 중복을 조회할 때 종료 시각이 시작 시각보다 늦지 않으면 400을 반환한다")
    void rejectsInvalidTimeForParticipantConflicts() {
        MeetingParticipantConflictRequestDTO request = conflictRequest(START_AT, null);

        assertThatThrownBy(() -> meetingService.findParticipantConflicts(request, HOST_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(exception.getReason()).isEqualTo(MeetingErrorCode.MEETING_INVALID_TIME.getMessage());
            });
        verifyNoInteractions(meetingParticipantRepository);
    }

    @Test
    @DisplayName("주최자가 상세를 조회하면 회의 정보와 참여자 목록을 반환한다")
    void getMeetingDetailByHost() {
        Meeting meeting = savedRoomMeeting();
        Member invitee = member(INVITEE_ID, "참여자");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.findAllWithMemberByMeetingId(MEETING_ID)).willReturn(List.of(
            participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED),
            participant(meeting, invitee, ParticipantRole.ATTENDEE, InviteStatus.PENDING)));

        MeetingDetailResponseDTO response = meetingService.getMeetingDetail(MEETING_ID, HOST_ID);

        assertThat(response.getMeetingId()).isEqualTo(MEETING_ID);
        assertThat(response.getTitle()).isEqualTo("주간 회의");
        assertThat(response.getMeetingRoomId()).isEqualTo(ROOM_ID);
        assertThat(response.getMeetingRoomName()).isEqualTo("회의실 A");
        assertThat(response.getLocation()).isNull();
        assertThat(response.getHostId()).isEqualTo(HOST_ID);
        assertThat(response.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(response.getParticipants())
            .extracting(MeetingParticipantResponseDTO::getMemberId, MeetingParticipantResponseDTO::getName,
                MeetingParticipantResponseDTO::getRole, MeetingParticipantResponseDTO::getInviteStatus)
            .containsExactly(
                tuple(HOST_ID, "주최자", ParticipantRole.HOST, InviteStatus.ACCEPTED),
                tuple(INVITEE_ID, "참여자", ParticipantRole.ATTENDEE, InviteStatus.PENDING));
    }

    @Test
    @DisplayName("외부 회의 상세는 회의실 정보 없이 장소와 상세 위치를 반환한다")
    void getExternalMeetingDetail() {
        Meeting meeting = Meeting.builder().host(host).title("외부 회의").location("강남역 카페")
            .locationDetail("2층").maxParticipants(4).startAt(START_AT).endAt(END_AT).build();
        ReflectionTestUtils.setField(meeting, "id", MEETING_ID);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.findAllWithMemberByMeetingId(MEETING_ID)).willReturn(List.of(
            participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED)));

        MeetingDetailResponseDTO response = meetingService.getMeetingDetail(MEETING_ID, HOST_ID);

        assertThat(response.getMeetingRoomId()).isNull();
        assertThat(response.getMeetingRoomName()).isNull();
        assertThat(response.getLocation()).isEqualTo("강남역 카페");
        assertThat(response.getLocationDetail()).isEqualTo("2층");
    }

    @ParameterizedTest
    @EnumSource(value = InviteStatus.class, names = {"PENDING", "ACCEPTED"})
    @DisplayName("초대에 응답 대기 중이거나 수락한 참여자는 상세를 조회할 수 있다")
    void getMeetingDetailByInvitee(InviteStatus inviteStatus) {
        Meeting meeting = savedRoomMeeting();
        Member invitee = member(INVITEE_ID, "참여자");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.findAllWithMemberByMeetingId(MEETING_ID)).willReturn(List.of(
            participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED),
            participant(meeting, invitee, ParticipantRole.ATTENDEE, inviteStatus)));

        MeetingDetailResponseDTO response = meetingService.getMeetingDetail(MEETING_ID, INVITEE_ID);

        assertThat(response.getMeetingId()).isEqualTo(MEETING_ID);
    }

    @ParameterizedTest
    @EnumSource(value = InviteStatus.class, names = {"DECLINED", "CANCELED"})
    @DisplayName("초대를 거절했거나 초대가 취소된 참여자가 상세를 조회하면 403을 반환한다")
    void rejectsDeclinedOrCanceledInvitee(InviteStatus inviteStatus) {
        Meeting meeting = savedRoomMeeting();
        Member invitee = member(INVITEE_ID, "참여자");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.findAllWithMemberByMeetingId(MEETING_ID)).willReturn(List.of(
            participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED),
            participant(meeting, invitee, ParticipantRole.ATTENDEE, inviteStatus)));

        assertDetailError(INVITEE_ID, HttpStatus.FORBIDDEN, MeetingErrorCode.MEETING_ACCESS_DENIED.getMessage());
    }

    @Test
    @DisplayName("참여자가 아닌 회원이 상세를 조회하면 403을 반환한다")
    void rejectsNonParticipant() {
        Meeting meeting = savedRoomMeeting();
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.findAllWithMemberByMeetingId(MEETING_ID)).willReturn(List.of(
            participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED)));

        assertDetailError(INVITEE_ID, HttpStatus.FORBIDDEN, MeetingErrorCode.MEETING_ACCESS_DENIED.getMessage());
    }

    @Test
    @DisplayName("없는 회의의 상세를 조회하면 404를 반환한다")
    void rejectsMissingMeeting() {
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.empty());

        assertDetailError(HOST_ID, HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다.");
        verify(meetingParticipantRepository, never()).findAllWithMemberByMeetingId(any());
    }

    @Test
    @DisplayName("수정할 시작 시각이 지난 시간이면 400을 반환하고 회의를 바꾸지 않는다")
    void rejectsUpdateToPastStartAt() {
        Meeting meeting = savedRoomMeeting();
        LocalDateTime pastStartAt = LocalDateTime.now().minusHours(1);
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        request.setStartAt(pastStartAt);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        willThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, PAST_START_REASON))
            .given(meetingCreateValidator).validateMeetingTime(pastStartAt, END_AT);

        assertThatThrownBy(() -> meetingService.updateMeeting(MEETING_ID, request, HOST_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(exception.getReason()).isEqualTo(PAST_START_REASON);
            });
        assertThat(meeting.getStartAt()).isEqualTo(START_AT);
        assertThat(meeting.getTitle()).isEqualTo("주간 회의");
    }

    @Test
    @DisplayName("시작 시각을 바꾸면 지난 시간인지 검사한 뒤 수정한다")
    void checksStartAtWhenUpdatingStartAt() {
        Meeting meeting = savedRoomMeeting();
        LocalDateTime newStartAt = START_AT.minusMinutes(30);
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setStartAt(newStartAt);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        MeetingResponseDTO response = meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        verify(meetingCreateValidator).validateMeetingTime(newStartAt, END_AT);
        assertThat(response.getStartAt()).isEqualTo(newStartAt);
    }

    @Test
    @DisplayName("주최자가 시작하지 않은 진행 중 회의의 시작 시각을 옮기면 예정으로 되돌린다")
    void returnsToScheduledWhenUnstartedMeetingIsMoved() {
        Meeting meeting = savedRoomMeeting();
        ReflectionTestUtils.setField(meeting, "status", MeetingStatus.IN_PROGRESS);
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setStartAt(START_AT.plusMinutes(30));
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.SCHEDULED);
    }

    @Test
    @DisplayName("주최자가 이미 시작한 회의는 시작 시각을 옮겨도 진행 중으로 둔다")
    void keepsInProgressWhenStartedMeetingIsMoved() {
        Meeting meeting = savedRoomMeeting();
        ReflectionTestUtils.setField(meeting, "status", MeetingStatus.IN_PROGRESS);
        ReflectionTestUtils.setField(meeting, "broadcastStartedAt", START_AT);
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setStartAt(START_AT.plusMinutes(30));
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("시작 시각을 보내지 않은 수정은 지난 시간 검사를 하지 않는다")
    void skipsStartAtCheckWithoutStartAt() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        MeetingResponseDTO response = meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        verify(meetingCreateValidator, never()).validateMeetingTime(any(), any());
        assertThat(response.getTitle()).isEqualTo("바뀐 회의");
    }

    @Test
    @DisplayName("주최자가 아닌 회원이 회의를 수정하면 403을 반환하고 회의를 바꾸지 않는다")
    void rejectsUpdateByNonHost() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        assertThatThrownBy(() -> meetingService.updateMeeting(MEETING_ID, request, INVITEE_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(exception.getReason()).isEqualTo(MeetingErrorCode.MEETING_NOT_HOST.getMessage());
            });
        assertThat(meeting.getTitle()).isEqualTo("주간 회의");
    }

    @Test
    @DisplayName("주최자가 아닌 회원이 회의를 취소하면 403을 반환하고 회의를 취소하지 않는다")
    void rejectsCancelByNonHost() {
        Meeting meeting = savedRoomMeeting();
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        assertThatThrownBy(() -> meetingService.cancelMeeting(MEETING_ID, INVITEE_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(exception.getReason()).isEqualTo(MeetingErrorCode.MEETING_NOT_HOST.getMessage());
            });
        assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.SCHEDULED);
    }

    @Test
    @DisplayName("주최자는 회의를 취소할 수 있다")
    void cancelsMeetingByHost() {
        Meeting meeting = savedRoomMeeting();
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        meetingService.cancelMeeting(MEETING_ID, HOST_ID);

        assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.CANCELED);
    }

    @Test
    @DisplayName("회의를 수정하면 커밋 후 응답 대기·수락한 참여자에게만 수정 알림을 보낸다")
    void sendsUpdateNotificationAfterCommit() {
        Meeting meeting = savedRoomMeeting();
        Receivers receivers = givenParticipants(meeting);
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        TransactionSynchronizationManager.initSynchronization();
        try {
            meetingService.updateMeeting(MEETING_ID, request, HOST_ID);
            // 커밋 전에는 알림을 보내지 않는다
            verifyNoInteractions(notificationService);

            commit();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertNotified(receivers, meeting, NotificationType.MEETING_UPDATED, "'바뀐 회의' 회의가 수정되었습니다.");
    }

    @Test
    @DisplayName("회의를 취소하면 커밋 후 응답 대기·수락한 참여자에게만 취소 알림을 보낸다")
    void sendsCancelNotificationAfterCommit() {
        Meeting meeting = savedRoomMeeting();
        Receivers receivers = givenParticipants(meeting);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        TransactionSynchronizationManager.initSynchronization();
        try {
            meetingService.cancelMeeting(MEETING_ID, HOST_ID);
            verifyNoInteractions(notificationService);

            commit();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertNotified(receivers, meeting, NotificationType.MEETING_CANCELED, "'주간 회의' 회의가 취소되었습니다.");
    }

    @Test
    @DisplayName("주최자가 아닌 회원의 수정 요청이 403으로 막히면 알림을 보내지 않는다")
    void skipsNotificationWhenNonHostUpdates() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThatThrownBy(() -> meetingService.updateMeeting(MEETING_ID, request, INVITEE_ID))
                .isInstanceOf(ResponseStatusException.class);

            assertThat(TransactionSynchronizationManager.getSynchronizations()).isEmpty();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("주최자가 아닌 회원이 끝난 회의를 수정하면 409가 아닌 403을 반환한다")
    void checksHostBeforeEndedMeeting() {
        Meeting meeting = savedRoomMeeting();
        ReflectionTestUtils.setField(meeting, "status", MeetingStatus.ENDED);
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        assertThatThrownBy(() -> meetingService.updateMeeting(MEETING_ID, request, INVITEE_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("다른 소속의 회의실로 바꾸면 400을 반환하고 회의를 바꾸지 않는다")
    void rejectsUpdateToOtherOrganizationRoom() {
        Meeting meeting = savedRoomMeeting();
        MeetingRoom otherRoom = otherRoom();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setMeetingRoomId(OTHER_ROOM_ID);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingRoomRepository.findById(OTHER_ROOM_ID)).willReturn(Optional.of(otherRoom));
        willThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, ROOM_ORGANIZATION_REASON))
            .given(meetingCreateValidator).validateMeetingRoomOrganization(host, otherRoom);

        assertThatThrownBy(() -> meetingService.updateMeeting(MEETING_ID, request, HOST_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(exception.getReason()).isEqualTo(ROOM_ORGANIZATION_REASON);
            });
        assertThat(meeting.getMeetingRoom()).isEqualTo(meetingRoom);
    }

    @Test
    @DisplayName("회의실을 바꾸면 소속을 검사한 뒤 수정한다")
    void checksRoomOrganizationWhenUpdatingRoom() {
        Meeting meeting = savedRoomMeeting();
        MeetingRoom otherRoom = otherRoom();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setMeetingRoomId(OTHER_ROOM_ID);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingRoomRepository.findById(OTHER_ROOM_ID)).willReturn(Optional.of(otherRoom));

        MeetingResponseDTO response = meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        verify(meetingCreateValidator).validateMeetingRoomOrganization(host, otherRoom);
        assertThat(response.getMeetingRoomId()).isEqualTo(OTHER_ROOM_ID);
    }

    @Test
    @DisplayName("회의실을 보내지 않은 수정은 소속 검사를 하지 않는다")
    void skipsRoomOrganizationCheckWithoutRoom() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        verify(meetingCreateValidator, never()).validateMeetingRoomOrganization(any(), any());
    }

    private MeetingRoom otherRoom() {
        MeetingRoom room = MeetingRoom.builder().name("회의실 B").capacity(6).build();
        ReflectionTestUtils.setField(room, "id", OTHER_ROOM_ID);
        return room;
    }

    @Test
    @DisplayName("최대 인원을 현재 참여 인원보다 적게 바꾸면 400을 반환하고 회의를 바꾸지 않는다")
    void rejectsMaxParticipantsBelowParticipantCount() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setMaxParticipants(2);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.countByMeetingIdAndInviteStatusIn(
            MEETING_ID, List.of(InviteStatus.PENDING, InviteStatus.ACCEPTED))).willReturn(3L);

        assertThatThrownBy(() -> meetingService.updateMeeting(MEETING_ID, request, HOST_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(exception.getReason()).isEqualTo("최대 참여 인원은 현재 참여 인원(3명)보다 적을 수 없습니다.");
            });
        assertThat(meeting.getMaxParticipants()).isEqualTo(4);
    }

    @Test
    @DisplayName("최대 인원을 현재 참여 인원과 같게 바꾸면 수정한다")
    void updatesMaxParticipantsEqualToParticipantCount() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setMaxParticipants(3);
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.countByMeetingIdAndInviteStatusIn(
            MEETING_ID, List.of(InviteStatus.PENDING, InviteStatus.ACCEPTED))).willReturn(3L);

        MeetingResponseDTO response = meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        assertThat(response.getMaxParticipants()).isEqualTo(3);
    }

    @Test
    @DisplayName("최대 인원을 보내지 않은 수정은 참여 인원을 세지 않는다")
    void skipsParticipantCountWithoutMaxParticipants() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setTitle("바뀐 회의");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        verify(meetingParticipantRepository, never()).countByMeetingIdAndInviteStatusIn(any(), any());
    }

    @Test
    @DisplayName("외부 회의의 상세 안내만 보내면 장소는 그대로 두고 상세 안내를 바꾼다")
    void updatesLocationDetailOnly() {
        Meeting meeting = savedExternalMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setLocationDetail("창가 자리");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        assertThat(meeting.getLocation()).isEqualTo("강남역 카페");
        assertThat(meeting.getLocationDetail()).isEqualTo("창가 자리");
    }

    @Test
    @DisplayName("상세 안내에 공백만 보내면 상세 안내를 비운다")
    void clearsLocationDetailWithBlank() {
        Meeting meeting = savedExternalMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setLocationDetail("   ");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        meetingService.updateMeeting(MEETING_ID, request, HOST_ID);

        assertThat(meeting.getLocationDetail()).isNull();
    }

    @Test
    @DisplayName("회의실 회의에 상세 안내만 보내면 400을 반환한다")
    void rejectsLocationDetailOnlyForRoomMeeting() {
        Meeting meeting = savedRoomMeeting();
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setLocationDetail("창가 자리");
        given(meetingRepository.findById(MEETING_ID)).willReturn(Optional.of(meeting));

        assertThatThrownBy(() -> meetingService.updateMeeting(MEETING_ID, request, HOST_ID))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(exception.getReason()).isEqualTo(MeetingErrorCode.MEETING_INVALID_PLACE.getMessage());
            });
        assertThat(meeting.getLocationDetail()).isNull();
    }

    @Test
    @DisplayName("외부 회의를 예약할 때 빈 상세 안내를 보내면 상세 안내 없이 저장한다")
    void createsExternalMeetingWithBlankLocationDetail() {
        MeetingCreateRequestDTO request = new MeetingCreateRequestDTO();
        request.setLocation("강남역 카페");
        request.setLocationDetail("");
        request.setTitle("외부 회의");
        request.setStartAt(START_AT);
        request.setEndAt(END_AT);
        request.setMaxParticipants(4);
        given(memberRepository.findById(HOST_ID)).willReturn(Optional.of(host));

        MeetingResponseDTO response = meetingService.createMeeting(request, HOST_ID);

        assertThat(response.getLocation()).isEqualTo("강남역 카페");
        assertThat(response.getLocationDetail()).isNull();
    }

    private void givenConflicts(Set<Long> memberIds, List<Member> conflictingMembers) {
        given(meetingParticipantRepository.findMembersWithOverlappingMeeting(memberIds,
            List.of(InviteStatus.PENDING, InviteStatus.ACCEPTED),
            List.of(MeetingStatus.CANCELED, MeetingStatus.ENDED), START_AT, END_AT)).willReturn(conflictingMembers);
    }

    private MeetingParticipantConflictRequestDTO conflictRequest(LocalDateTime endAt, List<Long> memberIds) {
        MeetingParticipantConflictRequestDTO request = new MeetingParticipantConflictRequestDTO();
        request.setStartAt(START_AT);
        request.setEndAt(endAt);
        request.setMemberIds(memberIds);
        return request;
    }

    private Meeting savedExternalMeeting() {
        Meeting meeting = Meeting.builder().host(host).title("외부 회의").location("강남역 카페")
            .locationDetail("2층").maxParticipants(4).startAt(START_AT).endAt(END_AT).build();
        ReflectionTestUtils.setField(meeting, "id", MEETING_ID);
        return meeting;
    }

    private Meeting savedRoomMeeting() {
        Meeting meeting = Meeting.builder().host(host).meetingRoom(meetingRoom).title("주간 회의")
            .maxParticipants(4).startAt(START_AT).endAt(END_AT).build();
        ReflectionTestUtils.setField(meeting, "id", MEETING_ID);
        ReflectionTestUtils.setField(meeting, "createdAt", CREATED_AT);
        return meeting;
    }

    private Member member(Long id, String name) {
        Member member = Member.builder().provider(AuthProvider.KAKAO).providerId("member-" + id).name(name).build();
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    private MeetingParticipant participant(Meeting meeting, Member member, ParticipantRole role,
                                           InviteStatus inviteStatus) {
        return MeetingParticipant.builder().meeting(meeting).member(member).role(role).inviteStatus(inviteStatus)
            .build();
    }

    // 알림 대상 확인용 참여자: 주최자, 응답 대기, 수락, 거절, 초대 취소
    private record Receivers(Member pending, Member accepted, Member declined, Member canceled) {
    }

    private Receivers givenParticipants(Meeting meeting) {
        Receivers receivers = new Receivers(member(2L, "대기"), member(3L, "수락"), member(4L, "거절"),
            member(5L, "취소"));
        given(meetingParticipantRepository.findAllWithMemberByMeetingId(MEETING_ID)).willReturn(List.of(
            participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED),
            participant(meeting, receivers.pending(), ParticipantRole.ATTENDEE, InviteStatus.PENDING),
            participant(meeting, receivers.accepted(), ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED),
            participant(meeting, receivers.declined(), ParticipantRole.ATTENDEE, InviteStatus.DECLINED),
            participant(meeting, receivers.canceled(), ParticipantRole.ATTENDEE, InviteStatus.CANCELED)
        ));
        return receivers;
    }

    // 트랜잭션 커밋 뒤의 동작(afterCommit)을 실행한다
    private void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    private void assertNotified(Receivers receivers, Meeting meeting, NotificationType type, String message) {
        verify(notificationService).createNotification(receivers.pending(), meeting, host, type, message);
        verify(notificationService).createNotification(receivers.accepted(), meeting, host, type, message);
        verify(notificationService, never()).createNotification(eq(receivers.declined()), any(), any(), any(), any());
        verify(notificationService, never()).createNotification(eq(receivers.canceled()), any(), any(), any(), any());
        verify(notificationService, never()).createNotification(eq(host), any(), any(), any(), any());
    }

    // 상세 조회 예외의 상태와 문구를 확인한다
    private void assertDetailError(Long memberId, HttpStatus status, String reason) {
        assertThatThrownBy(() -> meetingService.getMeetingDetail(MEETING_ID, memberId))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(status);
                assertThat(exception.getReason()).isEqualTo(reason);
            });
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
