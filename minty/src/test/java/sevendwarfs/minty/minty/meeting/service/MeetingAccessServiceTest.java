package sevendwarfs.minty.minty.meeting.service;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sevendwarfs.minty.minty.common.exception.BusinessException;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.meeting;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.member;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.participant;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.withId;

@ExtendWith(MockitoExtension.class)
class MeetingAccessServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @InjectMocks
    private MeetingAccessService meetingAccessService;

    private Member host;
    private Meeting meeting;

    @BeforeEach
    void setUp() {
        host = withId(member("host", "홍길동", null, MemberStatus.ACTIVE), 1L);
        meeting = withId(meeting(host, "access-test"), 10L);
    }

    @Test
    @DisplayName("호스트는 초대 상태와 관계없이 자신의 참여자 행을 받는다")
    void getAccessibleParticipant_host() {
        // given
        MeetingParticipant hostParticipant = withId(
                participant(meeting, host, ParticipantRole.HOST, InviteStatus.PENDING), 100L);
        givenMeeting(List.of(hostParticipant));

        // when
        MeetingParticipant result = meetingAccessService.getAccessibleParticipant(10L, 1L);

        // then
        assertThat(result).isSameAs(hostParticipant);
    }

    @Test
    @DisplayName("초대를 수락한 참석자는 조회할 수 있다")
    void getAccessibleParticipant_accepted() {
        // given
        Member attendee = withId(member("attendee", "김철수", null, MemberStatus.ACTIVE), 2L);
        MeetingParticipant accepted = withId(
                participant(meeting, attendee, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED), 101L);
        givenMeeting(List.of(accepted));

        // when
        MeetingParticipant result = meetingAccessService.getAccessibleParticipant(10L, 2L);

        // then
        assertThat(result).isSameAs(accepted);
    }

    @ParameterizedTest
    @EnumSource(value = InviteStatus.class, names = {"PENDING", "DECLINED", "CANCELED"})
    @DisplayName("수락하지 않은 참석자는 MEETING_ACCESS_DENIED 예외가 난다")
    void getAccessibleParticipant_notAccepted(InviteStatus inviteStatus) {
        // given
        Member attendee = withId(member("attendee", "김철수", null, MemberStatus.ACTIVE), 2L);
        givenMeeting(List.of(withId(
                participant(meeting, attendee, ParticipantRole.ATTENDEE, inviteStatus), 101L)));

        // when & then
        assertDenied(2L);
    }

    @Test
    @DisplayName("참여자가 아니면 MEETING_ACCESS_DENIED 예외가 난다")
    void getAccessibleParticipant_nonParticipant() {
        // given
        givenMeeting(List.of());

        // when & then
        assertDenied(99L);
    }

    @ParameterizedTest
    @EnumSource(ParticipantRole.class)
    @DisplayName("탈퇴한 회원은 역할과 관계없이 MEETING_ACCESS_DENIED 예외가 난다")
    void getAccessibleParticipant_withdrawn(ParticipantRole role) {
        // given
        Member withdrawn = withId(member("withdrawn", null, null, MemberStatus.WITHDRAWN), 3L);
        givenMeeting(List.of(withId(participant(meeting, withdrawn, role, InviteStatus.ACCEPTED), 102L)));

        // when & then
        assertDenied(3L);
    }

    @Test
    @DisplayName("회의가 없으면 참여자 조회 전에 MEETING_NOT_FOUND 예외가 난다")
    void getAccessibleParticipant_notFound() {
        // given
        given(meetingRepository.findRecordMeetingById(99L)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> meetingAccessService.getAccessibleParticipant(99L, 1L))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(MeetingErrorCode.MEETING_NOT_FOUND));
        verifyNoInteractions(meetingParticipantRepository);
    }

    private void givenMeeting(List<MeetingParticipant> participants) {
        given(meetingRepository.findRecordMeetingById(10L)).willReturn(Optional.of(meeting));
        given(meetingParticipantRepository.findRecordParticipants(10L)).willReturn(participants);
    }

    private void assertDenied(Long memberId) {
        assertThatThrownBy(() -> meetingAccessService.getAccessibleParticipant(10L, memberId))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(MeetingErrorCode.MEETING_ACCESS_DENIED));
    }
}

