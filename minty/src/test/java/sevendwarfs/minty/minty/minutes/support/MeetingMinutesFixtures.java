package sevendwarfs.minty.minty.minutes.support;

import java.time.LocalDateTime;
import org.springframework.test.util.ReflectionTestUtils;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;

/**
 * 회의 기록 조회 테스트용 엔티티를 만듭니다. 빌더가 정하지 않는 상태 값은 리플렉션으로 채웁니다.
 */
public final class MeetingMinutesFixtures {

    public static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 15, 14, 0);

    private MeetingMinutesFixtures() {
    }

    public static <T> T withId(T entity, Long id) {
        return with(entity, "id", id);
    }

    public static <T> T with(T entity, String field, Object value) {
        ReflectionTestUtils.setField(entity, field, value);
        return entity;
    }

    public static Member member(String providerId, String name, String nickname, MemberStatus status) {
        Member member = Member.builder().provider(AuthProvider.KAKAO).providerId(providerId).name(name).build();
        with(member, "nickname", nickname);
        return with(member, "status", status);
    }

    public static Organization organization(String name) {
        return Organization.builder().name(name).build();
    }

    public static MeetingRoom room(Organization organization, String name, int capacity) {
        return MeetingRoom.builder().organization(organization).name(name).capacity(capacity).build();
    }

    public static Meeting meeting(Member host, MeetingRoom room, MeetingStatus status) {
        Meeting meeting = Meeting.builder().host(host).meetingRoom(room).title("주간 회의").maxParticipants(10)
                .startAt(START_AT).endAt(START_AT.plusHours(1)).agenda("진행 상황 공유").build();
        return with(meeting, "status", status);
    }

    public static Meeting meeting(Member host, String location) {
        Meeting meeting = Meeting.builder().host(host).location(location).title("주간 회의").maxParticipants(10)
                .startAt(START_AT).endAt(START_AT.plusHours(1)).agenda("진행 상황 공유").build();
        return with(meeting, "status", MeetingStatus.ENDED);
    }

    public static MeetingParticipant participant(Meeting meeting, Member member, ParticipantRole role,
            InviteStatus inviteStatus) {
        return MeetingParticipant.builder().meeting(meeting).member(member).role(role)
                .inviteStatus(inviteStatus).build();
    }

    public static Recording recording(Meeting meeting, String filePath) {
        return Recording.builder().meeting(meeting).filePath(filePath).durationSeconds(60).build();
    }

    public static Transcript transcript(Recording recording, TranscriptStatus status) {
        return transcript(recording, status, null);
    }

    public static Transcript transcript(Recording recording, TranscriptStatus status, String content) {
        Transcript transcript = with(Transcript.builder().recording(recording).build(), "status", status);
        return with(transcript, "content", content);
    }

    public static Minutes minutes(Meeting meeting, MinutesStatus status, String content, MeetingParticipant editor) {
        Minutes minutes = Minutes.builder().meeting(meeting).build();
        with(minutes, "status", status);
        with(minutes, "content", content);
        return with(minutes, "lastEditor", editor);
    }

    public static String minutesDocument() {
        return minutesDocument("진행 상황 요약");
    }

    public static String minutesDocument(String summary) {
        return "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":"
                + "[{\"type\":\"text\",\"text\":\"" + summary + "\"}]}]}";
    }
}
