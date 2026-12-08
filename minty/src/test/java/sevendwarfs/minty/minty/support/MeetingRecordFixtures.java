package sevendwarfs.minty.minty.support;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.MeetingType;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.document.MinutesDocumentFactory;
import sevendwarfs.minty.minty.minutes.document.MinutesDocumentFactory.ActionItem;
import tools.jackson.databind.json.JsonMapper;

public final class MeetingRecordFixtures {

    public static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 15, 14, 0);
    private static final MinutesDocumentFactory DOCUMENT_FACTORY =
            new MinutesDocumentFactory(JsonMapper.builder().build());

    private MeetingRecordFixtures() {
    }

    public static Member member(String providerId, String name, String nickname, MemberStatus status) {
        return Member.create(AuthProvider.GOOGLE, providerId, name, nickname, status);
    }

    public static Meeting meeting(Member host, String roomCode) {
        return Meeting.create(host, null, MeetingType.ONLINE, "주간 회의", roomCode, null,
                START_AT, START_AT.plusHours(1), "진행 상황 공유", MeetingStatus.ENDED);
    }

    public static MeetingParticipant participant(Meeting meeting, Member member, ParticipantRole role,
            InviteStatus inviteStatus) {
        return MeetingParticipant.create(meeting, member, role, inviteStatus, START_AT);
    }

    public static <T> T withId(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    public static String minutesDocument() {
        return DOCUMENT_FACTORY.create("핵심 요약", List.of("일정 확정"),
                List.of(new ActionItem("자료 정리", "홍길동", LocalDate.of(2026, 12, 20))));
    }
}

