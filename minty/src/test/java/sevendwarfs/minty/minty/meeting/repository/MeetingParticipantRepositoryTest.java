package sevendwarfs.minty.minty.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MeetingParticipantRepositoryTest {

    private static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 20, 14, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2026, 12, 20, 15, 0);

    @Autowired
    private MeetingParticipantRepository meetingParticipantRepository;

    @Autowired
    private EntityManager entityManager;

    private Member host;
    private Member invitee;

    @BeforeEach
    void setUp() {
        host = saveMember("conflict-host");
        invitee = saveMember("conflict-invitee");
    }

    @ParameterizedTest
    @CsvSource({
        "PENDING, SCHEDULED, true",
        "ACCEPTED, SCHEDULED, true",
        "ACCEPTED, IN_PROGRESS, true",
        "DECLINED, SCHEDULED, false",
        "CANCELED, SCHEDULED, false",
        "ACCEPTED, CANCELED, false",
        "ACCEPTED, ENDED, false"
    })
    @DisplayName("응답 대기·수락한 회의만 겹침으로 보고, 취소됐거나 끝난 회의는 뺀다")
    void filtersByStatus(InviteStatus inviteStatus, MeetingStatus meetingStatus, boolean conflicts) {
        // given
        saveMeeting(START_AT, END_AT, meetingStatus, inviteStatus);

        // when
        List<Long> memberIds = findConflictingIds(List.of(invitee.getId()));

        // then
        assertThat(memberIds.contains(invitee.getId())).isEqualTo(conflicts);
    }

    @ParameterizedTest
    @CsvSource({
        "13:00, 14:00, false",
        "15:00, 16:00, false",
        "13:30, 14:01, true",
        "14:59, 16:00, true",
        "14:15, 14:45, true",
        "13:00, 16:00, true"
    })
    @DisplayName("시간이 조금이라도 겹치면 찾고, 끝과 시작이 맞닿기만 하면 찾지 않는다")
    void filtersByTime(String start, String end, boolean conflicts) {
        // given
        saveMeeting(LocalDateTime.parse("2026-12-20T" + start), LocalDateTime.parse("2026-12-20T" + end),
            MeetingStatus.SCHEDULED, InviteStatus.ACCEPTED);

        // when
        List<Long> memberIds = findConflictingIds(List.of(invitee.getId()));

        // then
        assertThat(memberIds.contains(invitee.getId())).isEqualTo(conflicts);
    }

    @Test
    @DisplayName("겹치는 회의가 여러 개여도 회원은 한 번만, 물어본 회원만 찾는다")
    void findsRequestedMembersOnce() {
        // given
        Member freeMember = saveMember("conflict-free");
        saveMeeting(START_AT, END_AT, MeetingStatus.SCHEDULED, InviteStatus.ACCEPTED);
        saveMeeting(START_AT, END_AT, MeetingStatus.SCHEDULED, InviteStatus.PENDING);

        // when & then
        assertThat(findConflictingIds(List.of(host.getId(), invitee.getId(), freeMember.getId())))
            .containsExactly(host.getId(), invitee.getId());
        assertThat(findConflictingIds(List.of(invitee.getId()))).containsExactly(invitee.getId());
    }

    private List<Long> findConflictingIds(List<Long> memberIds) {
        entityManager.flush();
        entityManager.clear();
        return meetingParticipantRepository.findMembersWithOverlappingMeeting(memberIds,
                List.of(InviteStatus.PENDING, InviteStatus.ACCEPTED),
                List.of(MeetingStatus.CANCELED, MeetingStatus.ENDED), START_AT, END_AT)
            .stream()
            .map(Member::getId)
            .toList();
    }

    private Member saveMember(String providerId) {
        Member member = Member.builder().provider(AuthProvider.KAKAO).providerId(providerId).name("회원").build();
        entityManager.persist(member);
        return member;
    }

    private void saveMeeting(LocalDateTime startAt, LocalDateTime endAt, MeetingStatus meetingStatus,
                             InviteStatus inviteStatus) {
        Meeting meeting = Meeting.builder()
            .host(host)
            .title("회의")
            .location("외부 장소")
            .maxParticipants(4)
            .startAt(startAt)
            .endAt(endAt)
            .build();
        ReflectionTestUtils.setField(meeting, "status", meetingStatus);
        entityManager.persist(meeting);
        saveParticipant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED);
        saveParticipant(meeting, invitee, ParticipantRole.ATTENDEE, inviteStatus);
    }

    private void saveParticipant(Meeting meeting, Member member, ParticipantRole role, InviteStatus inviteStatus) {
        entityManager.persist(MeetingParticipant.builder()
            .meeting(meeting)
            .member(member)
            .role(role)
            .inviteStatus(inviteStatus)
            .build());
    }
}
