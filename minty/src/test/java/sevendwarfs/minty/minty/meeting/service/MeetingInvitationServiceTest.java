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
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class MeetingInvitationServiceTest {

    private static final Long MEETING_ID = 1L;
    private static final Long MEMBER_ID = 2L;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private MeetingInvitationService meetingInvitationService;

    private Meeting meeting;
    private Member member;

    @BeforeEach
    void setUp() {
        Member host = Member.builder().provider(AuthProvider.KAKAO).providerId("host").name("주최자").build();
        member = Member.builder().provider(AuthProvider.KAKAO).providerId("invitee").name("참석자").build();
        meeting = Meeting.builder()
            .host(host)
            .title("주간 회의")
            .location("강남역 스터디카페")
            .maxParticipants(5)
            .startAt(LocalDateTime.of(2026, 12, 20, 14, 0))
            .endAt(LocalDateTime.of(2026, 12, 20, 15, 0))
            .build();
    }

    @Test
    @DisplayName("대기 중인 초대를 수락하면 상태가 ACCEPTED로 바뀐다")
    void acceptInvitation() {
        MeetingParticipant participant = participant(ParticipantRole.ATTENDEE, InviteStatus.PENDING);
        givenParticipant(participant);

        meetingInvitationService.respondToInvitation(MEETING_ID, MEMBER_ID, InviteStatus.ACCEPTED);

        assertThat(participant.getInviteStatus()).isEqualTo(InviteStatus.ACCEPTED);
    }

    @Test
    @DisplayName("대기 중인 초대를 거절하면 상태가 DECLINED로 바뀐다")
    void declineInvitation() {
        MeetingParticipant participant = participant(ParticipantRole.ATTENDEE, InviteStatus.PENDING);
        givenParticipant(participant);

        meetingInvitationService.respondToInvitation(MEETING_ID, MEMBER_ID, InviteStatus.DECLINED);

        assertThat(participant.getInviteStatus()).isEqualTo(InviteStatus.DECLINED);
    }

    @Test
    @DisplayName("진행 중인 회의의 초대도 수락할 수 있다")
    void acceptInvitationOfMeetingInProgress() {
        ReflectionTestUtils.setField(meeting, "status", MeetingStatus.IN_PROGRESS);
        MeetingParticipant participant = participant(ParticipantRole.ATTENDEE, InviteStatus.PENDING);
        givenParticipant(participant);

        meetingInvitationService.respondToInvitation(MEETING_ID, MEMBER_ID, InviteStatus.ACCEPTED);

        assertThat(participant.getInviteStatus()).isEqualTo(InviteStatus.ACCEPTED);
    }

    @Test
    @DisplayName("종료된 회의의 초대에 응답하면 409를 반환한다")
    void rejectsEndedMeeting() {
        ReflectionTestUtils.setField(meeting, "status", MeetingStatus.ENDED);
        givenParticipant(participant(ParticipantRole.ATTENDEE, InviteStatus.PENDING));

        assertRespondError(InviteStatus.ACCEPTED, HttpStatus.CONFLICT, "응답할 수 없는 회의입니다.");
    }

    @Test
    @DisplayName("수락·거절이 아닌 값을 보내면 400을 반환한다")
    void rejectsInvalidResponse() {
        assertRespondError(InviteStatus.PENDING, HttpStatus.BAD_REQUEST, "수락 또는 거절만 선택할 수 있습니다.");
    }

    @Test
    @DisplayName("초대받지 않은 회의에 응답하면 404를 반환한다")
    void rejectsNotInvited() {
        given(meetingParticipantRepository.findByMeetingIdAndMemberId(MEETING_ID, MEMBER_ID))
            .willReturn(Optional.empty());

        assertRespondError(InviteStatus.ACCEPTED, HttpStatus.NOT_FOUND, "초대받은 회의가 아닙니다.");
    }

    @Test
    @DisplayName("호스트가 응답하면 400을 반환한다")
    void rejectsHost() {
        givenParticipant(participant(ParticipantRole.HOST, InviteStatus.ACCEPTED));

        assertRespondError(InviteStatus.DECLINED, HttpStatus.BAD_REQUEST, "호스트는 초대에 응답할 수 없습니다.");
    }

    @Test
    @DisplayName("취소된 회의의 초대에 응답하면 409를 반환한다")
    void rejectsCanceledMeeting() {
        meeting.cancel();
        givenParticipant(participant(ParticipantRole.ATTENDEE, InviteStatus.PENDING));

        assertRespondError(InviteStatus.ACCEPTED, HttpStatus.CONFLICT, "응답할 수 없는 회의입니다.");
    }

    @Test
    @DisplayName("이미 응답한 초대에 다시 응답하면 409를 반환한다")
    void rejectsAlreadyResponded() {
        givenParticipant(participant(ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED));

        assertRespondError(InviteStatus.DECLINED, HttpStatus.CONFLICT, "이미 응답했거나 취소된 초대입니다.");
    }

    private MeetingParticipant participant(ParticipantRole role, InviteStatus inviteStatus) {
        return MeetingParticipant.builder()
            .meeting(meeting)
            .member(member)
            .role(role)
            .inviteStatus(inviteStatus)
            .build();
    }

    private void givenParticipant(MeetingParticipant participant) {
        given(meetingParticipantRepository.findByMeetingIdAndMemberId(MEETING_ID, MEMBER_ID))
            .willReturn(Optional.of(participant));
    }

    // 예외의 상태 코드와 문구를 확인한다
    private void assertRespondError(InviteStatus response, HttpStatus status, String reason) {
        assertThatThrownBy(() -> meetingInvitationService.respondToInvitation(MEETING_ID, MEMBER_ID, response))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(status);
                assertThat(exception.getReason()).isEqualTo(reason);
            });
    }
}
