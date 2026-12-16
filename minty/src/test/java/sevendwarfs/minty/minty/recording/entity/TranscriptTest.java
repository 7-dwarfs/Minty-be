package sevendwarfs.minty.minty.recording.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TranscriptTest {

    private static final LocalDateTime FAILED_AT = LocalDateTime.of(2026, 12, 16, 18, 0);

    @Test
    @DisplayName("워커에 맡기면 PROCESSING이 되고 작업 번호를 기억하며, 끝나면 DONE과 구간 JSON을 저장한다")
    void startProcessingAndComplete() {
        // given
        Transcript transcript = newTranscript();

        // when
        transcript.startProcessing("job-1");
        transcript.complete("[{\"start\":0.0,\"end\":1.5,\"text\":\"안녕하세요\"}]");

        // then
        assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.DONE);
        assertThat(transcript.getSttJobId()).isEqualTo("job-1");
        assertThat(transcript.getContent()).contains("안녕하세요");
        assertThat(transcript.getFailedAt()).isNull();
    }

    @Test
    @DisplayName("워커 실패는 3번까지 PENDING으로 되돌려 다시 보내고, 4번째 실패에서 FAILED와 실패 시각을 남긴다")
    void failAttempt_untilMaxRetryCount() {
        // given
        Transcript transcript = newTranscript();

        // when & then
        for (int retry = 1; retry <= Transcript.MAX_RETRY_COUNT; retry++) {
            transcript.startProcessing("job-" + retry);
            transcript.failAttempt(FAILED_AT);
            assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.PENDING);
            assertThat(transcript.getRetryCount()).isEqualTo(retry);
            assertThat(transcript.getSttJobId()).isNull();
            assertThat(transcript.getFailedAt()).isNull();
        }
        transcript.startProcessing("job-last");
        transcript.failAttempt(FAILED_AT);

        assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.FAILED);
        assertThat(transcript.getRetryCount()).isEqualTo(Transcript.MAX_RETRY_COUNT);
        assertThat(transcript.getFailedAt()).isEqualTo(FAILED_AT);
        assertThat(transcript.getSttJobId()).isNull();
    }

    @Test
    @DisplayName("호스트가 다시 변환하면 FAILED가 PENDING으로 돌아가고 실패 시각과 횟수가 초기화된다")
    void retryTranscription_resetsFailure() {
        // given
        Transcript transcript = newTranscript();
        transcript.fail(FAILED_AT);

        // when
        transcript.retryTranscription();

        // then
        assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.PENDING);
        assertThat(transcript.getFailedAt()).isNull();
        assertThat(transcript.getRetryCount()).isZero();
        assertThat(transcript.getSttJobId()).isNull();
    }

    @Test
    @DisplayName("빈 녹음은 워커에 보내지 않고 말소리 없음([])으로 DONE이 된다")
    void completeWithoutSpeech() {
        // given
        Transcript transcript = newTranscript();

        // when
        transcript.completeWithoutSpeech();

        // then
        assertThat(transcript.getStatus()).isEqualTo(TranscriptStatus.DONE);
        assertThat(transcript.getContent()).isEqualTo("[]");
    }

    @Test
    @DisplayName("상태가 맞지 않는 전이는 막는다: PENDING에서 완료, DONE에서 다시 변환")
    void invalidTransitions() {
        // given
        Transcript pending = newTranscript();
        Transcript done = newTranscript();
        done.completeWithoutSpeech();

        // when & then
        assertThatThrownBy(() -> pending.complete("[]")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(done::retryTranscription).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> done.fail(FAILED_AT)).isInstanceOf(IllegalStateException.class);
    }

    private Transcript newTranscript() {
        return Transcript.builder().recording(mock(Recording.class)).build();
    }
}
