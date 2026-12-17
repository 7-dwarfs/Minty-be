package sevendwarfs.minty.minty.minutes.entity;

import java.time.LocalDateTime;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;

class MinutesCompletionTest {

    private static final String CONTENT = "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}";
    private static final String OTHER = "{\"type\":\"doc\",\"content\":[]}";
    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 15, 16, 0);

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("요약을 시작하지 않은 회의록은 어느 완료 메서드로도 완료할 수 없다")
    void pendingCannotComplete(boolean withSummary) {
        // given
        Minutes minutes = newMinutes();

        // when & then
        assertThatThrownBy(() -> complete(minutes, withSummary)).isInstanceOf(IllegalStateException.class);
        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.PENDING);
        assertThat(minutes.getContent()).isNull();
    }

    @Test
    @DisplayName("실패한 회의록은 다시 시도하기 전에는 완료할 수 없다")
    void failedCannotComplete() {
        // given
        Minutes minutes = newMinutes();
        minutes.startProcessing();
        minutes.failGeneration(AT);

        // when & then
        assertThatThrownBy(() -> minutes.completeGeneration(CONTENT)).isInstanceOf(IllegalStateException.class);
        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.FAILED);
    }

    @Test
    @DisplayName("처리 중인 회의록은 한 인자 완료로도 완료되고 한 줄 요약은 비어 있다")
    void processingCompletes() {
        // given
        Minutes minutes = newMinutes();
        minutes.startProcessing();

        // when
        minutes.completeGeneration(CONTENT);

        // then
        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(minutes.getContent()).isEqualTo(CONTENT);
        assertThat(minutes.getOneLineSummary()).isNull();
        assertThat(minutes.getVersion()).isZero();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("이미 완료된 회의록을 다시 완료하면 거절하고 본문과 버전은 그대로다")
    void completedCannotCompleteAgain(boolean withSummary) {
        // given
        Minutes minutes = newMinutes();
        minutes.startProcessing();
        minutes.completeGeneration(CONTENT);

        // when & then
        assertThatThrownBy(() -> complete(minutes, withSummary, OTHER)).isInstanceOf(IllegalStateException.class);
        assertThat(minutes.getContent()).isEqualTo(CONTENT);
        assertThat(minutes.getVersion()).isZero();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("배포된 회의록을 다시 완료하면 거절하고 본문과 버전과 배포 정보는 그대로다")
    void publishedCannotCompleteAgain(boolean withSummary) {
        // given
        Meeting meeting = meeting(member("host", "홍길동", null, MemberStatus.ACTIVE), "회의실");
        Member hostMember = meeting.getHost();
        MeetingParticipant host = participant(meeting, hostMember, ParticipantRole.HOST, InviteStatus.ACCEPTED);
        Minutes minutes = Minutes.builder().meeting(meeting).build();
        minutes.startProcessing();
        minutes.completeGeneration(CONTENT);
        minutes.publish(host, AT);

        // when & then
        assertThatThrownBy(() -> complete(minutes, withSummary, OTHER)).isInstanceOf(IllegalStateException.class);
        assertThat(minutes.getContent()).isEqualTo(CONTENT);
        assertThat(minutes.getVersion()).isEqualTo(1);
        assertThat(minutes.getPublishedAt()).isEqualTo(AT);
        assertThat(minutes.getPublishedBy()).isSameAs(host);
    }

    private static Minutes newMinutes() {
        return Minutes.builder().meeting(meeting(member("host", "홍길동", null, MemberStatus.ACTIVE), "회의실")).build();
    }

    private static void complete(Minutes minutes, boolean withSummary) {
        complete(minutes, withSummary, CONTENT);
    }

    private static void complete(Minutes minutes, boolean withSummary, String content) {
        Consumer<String> action = withSummary ? c -> minutes.completeGeneration(c, "요약") : minutes::completeGeneration;
        action.accept(content);
    }
}
