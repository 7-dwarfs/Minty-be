package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MeetingCreateValidatorTest {

    private final MeetingCreateValidator validator = new MeetingCreateValidator();

    @Test
    @DisplayName("호스트를 포함한 초대 인원이 회의의 최대 인원과 같으면 통과한다")
    void acceptsParticipantsEqualToMax() {
        assertThatCode(() -> validator.validateParticipantLimit(5, invitees(4)))
            .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("호스트를 포함한 초대 인원이 회의의 최대 인원을 넘으면 400을 반환한다")
    void rejectsParticipantsOverMax() {
        assertThatThrownBy(() -> validator.validateParticipantLimit(5, invitees(5)))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(exception.getReason()).isEqualTo("호스트를 포함한 참여 인원은 최대 참여 인원(5명)을 넘을 수 없습니다.");
            });
    }

    @Test
    @DisplayName("초대한 사람이 없으면 호스트 1명만 세어 통과한다")
    void acceptsNoInvitees() {
        assertThatCode(() -> validator.validateParticipantLimit(1, null))
            .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("시작 시각이 지난 시간이면 400을 반환한다")
    void rejectsPastStartAt() {
        LocalDateTime startAt = LocalDateTime.now().minusMinutes(1);

        assertThatThrownBy(() -> validator.validateMeetingTime(startAt, startAt.plusHours(1)))
            .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(exception.getReason()).isEqualTo("회의 시작 시각은 현재 시각보다 빠를 수 없습니다.");
            });
    }

    @Test
    @DisplayName("시작 시각이 앞으로의 시간이면 통과한다")
    void acceptsFutureStartAt() {
        LocalDateTime startAt = LocalDateTime.now().plusHours(1);

        assertThatCode(() -> validator.validateMeetingTime(startAt, startAt.plusHours(1)))
            .doesNotThrowAnyException();
    }

    private List<Long> invitees(int count) {
        return LongStream.rangeClosed(1, count).boxed().toList();
    }
}
