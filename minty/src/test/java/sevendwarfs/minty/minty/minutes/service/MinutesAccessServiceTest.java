package sevendwarfs.minty.minty.minutes.service;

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
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesMeetingRepository;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesParticipantRepository;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.withId;

@ExtendWith(MockitoExtension.class)
class MinutesAccessServiceTest {

    @Mock
    private MeetingMinutesMeetingRepository meetingRepository;

    @Mock
    private MeetingMinutesParticipantRepository participantRepository;

    private MinutesAccessService minutesAccessService;

    private Meeting meeting;
    private Member hostMember;
    private MeetingParticipant host;

    @BeforeEach
    void setUp() {
        minutesAccessService = new MinutesAccessService(meetingRepository, participantRepository);
        hostMember = withId(member("host", "홍길동", null, MemberStatus.ACTIVE), 1L);
        meeting = withId(meeting(hostMember, null, MeetingStatus.ENDED), 10L);
        host = withId(participant(meeting, hostMember, ParticipantRole.HOST, InviteStatus.ACCEPTED), 100L);
    }

    @Test
    @DisplayName("호스트는 회의와 참여자 목록을 받는다")
    void findAccessibleMeeting_host() {
        // given
        given(meetingRepository.findWithRoomById(10L)).willReturn(Optional.of(meeting));
        given(participantRepository.findAllWithMemberByMeetingId(10L)).willReturn(List.of(host));

        // when
        AccessibleMeeting result = minutesAccessService.findAccessibleMeeting(10L, 1L);

        // then
        assertThat(result.meeting()).isSameAs(meeting);
        assertThat(result.participants()).containsExactly(host);
        assertThat(result.loginParticipant()).isSameAs(host);
    }

    @Test
    @DisplayName("회의가 없으면 MEETING_NOT_FOUND다")
    void findAccessibleMeeting_meetingNotFound() {
        // given
        given(meetingRepository.findWithRoomById(10L)).willReturn(Optional.empty());

        // when & then
        assertAccessError(MinutesErrorCode.MEETING_NOT_FOUND, 1L);
    }

    @Test
    @DisplayName("참여자가 아니면 MEETING_ACCESS_DENIED다")
    void findAccessibleMeeting_notParticipant() {
        // given
        givenParticipants(List.of(host));

        // when & then
        assertAccessError(MinutesErrorCode.MEETING_ACCESS_DENIED, 99L);
    }

    @Test
    @DisplayName("초대를 수락하지 않은 참석자는 MEETING_ACCESS_DENIED다")
    void findAccessibleMeeting_notAccepted() {
        // given
        Member pending = withId(member("pending", "김철수", null, MemberStatus.ACTIVE), 2L);
        givenParticipants(List.of(host,
                participant(meeting, pending, ParticipantRole.ATTENDEE, InviteStatus.PENDING)));

        // when & then
        assertAccessError(MinutesErrorCode.MEETING_ACCESS_DENIED, 2L);
    }

    @Test
    @DisplayName("탈퇴한 회원은 MEETING_ACCESS_DENIED다")
    void findAccessibleMeeting_withdrawn() {
        // given
        Member withdrawn = withId(member("withdrawn", "이영희", null, MemberStatus.WITHDRAWN), 2L);
        givenParticipants(List.of(host,
                participant(meeting, withdrawn, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED)));

        // when & then
        assertAccessError(MinutesErrorCode.MEETING_ACCESS_DENIED, 2L);
    }

    private void givenParticipants(List<MeetingParticipant> participants) {
        given(meetingRepository.findWithRoomById(10L)).willReturn(Optional.of(meeting));
        given(participantRepository.findAllWithMemberByMeetingId(10L)).willReturn(participants);
    }

    private void assertAccessError(MinutesErrorCode code, Long loginMemberId) {
        assertThatThrownBy(() -> minutesAccessService.findAccessibleMeeting(10L, loginMemberId))
                .isInstanceOfSatisfying(MinutesException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
    }
}
