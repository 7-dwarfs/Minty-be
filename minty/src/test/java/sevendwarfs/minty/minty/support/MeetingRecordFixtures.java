package sevendwarfs.minty.minty.support;

import java.time.LocalDateTime;
import org.springframework.test.util.ReflectionTestUtils;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

public final class MeetingRecordFixtures {

    public static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 15, 14, 0);

    private MeetingRecordFixtures() {
    }

    public static Member member(String providerId, String name, String nickname, MemberStatus status) {
        return Member.create(AuthProvider.GOOGLE, providerId, name, nickname, status);
    }

    public static Meeting meeting(Member host, String location) {
        return Meeting.create(host, null, "주간 회의", location, 10,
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
        return minutesDocument("핵심 요약");
    }

    // TipTap 문서 JSON을 직접 만든다.
    public static String minutesDocument(String text) {
        return "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\","
                + "\"content\":[{\"type\":\"text\",\"text\":\"" + text + "\"}]}]}";
    }
}
