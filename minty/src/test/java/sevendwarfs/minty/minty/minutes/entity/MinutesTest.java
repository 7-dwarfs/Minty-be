package sevendwarfs.minty.minty.minutes.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.minutesDocument;

class MinutesTest {

    @Test
    @DisplayName("AI 생성이 완료되면 문서를 저장하고 완료 상태로 바꾼다")
    void completeGeneration() {
        // given
        Minutes minutes = Minutes.create(null, MinutesStatus.PROCESSING, null, null);
        String content = minutesDocument();

        // when
        minutes.completeGeneration(content);

        // then
        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(minutes.getContent()).isEqualTo(content);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    @DisplayName("빈 문서로 생성 완료나 완료 상태의 회의록 생성을 할 수 없다")
    void completeGeneration_emptyContent(String content) {
        // given
        Minutes minutes = Minutes.create(null, MinutesStatus.PROCESSING, null, null);

        // when & then
        assertThatIllegalArgumentException().isThrownBy(() -> minutes.completeGeneration(content));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Minutes.create(null, MinutesStatus.COMPLETED, content, null));
        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.PROCESSING);
        assertThat(minutes.getContent()).isNull();
    }

    @Test
    @DisplayName("AI 생성에 실패하면 실패 상태로 바꾼다")
    void failGeneration() {
        // given
        Minutes minutes = Minutes.create(null, MinutesStatus.PROCESSING, null, null);

        // when
        minutes.failGeneration();

        // then
        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.FAILED);
        assertThat(minutes.getContent()).isNull();
    }
}

