//package sevendwarfs.minty.minty.minutes.entity;
//
//import java.time.LocalDateTime;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.params.ParameterizedTest;
//import org.junit.jupiter.params.provider.EnumSource;
//import org.junit.jupiter.params.provider.NullAndEmptySource;
//import org.junit.jupiter.params.provider.ValueSource;
//import sevendwarfs.minty.minty.meeting.entity.Meeting;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.assertj.core.api.Assertions.assertThatThrownBy;
//
//class MinutesTest {
//
//    private static final String CONTENT = "{\"type\":\"doc\",\"content\":[]}";
//    private static final String SUMMARY = "회의에서 다음 일정을 결정했습니다.";
//    private static final LocalDateTime FAILED_AT = LocalDateTime.of(2026, 12, 11, 10, 0);
//
//    @Test
//    @DisplayName("대기 중인 회의록의 요약을 시작하고 본문과 한줄 요약을 함께 저장한다")
//    void completeGeneration() {
//        // given
//        Minutes minutes = createMinutes(MinutesStatus.PENDING);
//
//        // when
//        minutes.startProcessing();
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.PROCESSING);
//        minutes.completeGeneration(CONTENT, SUMMARY);
//
//        // then
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
//        assertThat(minutes.getContent()).isEqualTo(CONTENT);
//        assertThat(minutes.getOneLineSummary()).isEqualTo(SUMMARY);
//        assertThat(minutes.getFailedAt()).isNull();
//    }
//
//    @Test
//    @DisplayName("요약에 실패하면 실패 시각을 남기고 재시도 시 비운 뒤 다시 완료할 수 있다")
//    void retryFailedGeneration() {
//        // given
//        Minutes minutes = createMinutes(MinutesStatus.PROCESSING);
//
//        // when
//        minutes.failGeneration(FAILED_AT);
//
//        // then
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.FAILED);
//        assertThat(minutes.getFailedAt()).isEqualTo(FAILED_AT);
//        assertThat(minutes.getContent()).isNull();
//        assertThat(minutes.getOneLineSummary()).isNull();
//
//        // when
//        minutes.retryGeneration();
//
//        // then
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.PENDING);
//        assertThat(minutes.getFailedAt()).isNull();
//
//        // when
//        minutes.startProcessing();
//        minutes.completeGeneration(CONTENT, SUMMARY);
//
//        // then
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
//        assertThat(minutes.getContent()).isEqualTo(CONTENT);
//        assertThat(minutes.getFailedAt()).isNull();
//    }
//
//    @ParameterizedTest
//    @EnumSource(value = MinutesStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
//    @DisplayName("대기 상태가 아니면 요약을 시작할 수 없다")
//    void startProcessing_invalidStatus(MinutesStatus status) {
//        // given
//        Minutes minutes = createMinutes(status);
//
//        // when & then
//        assertThatThrownBy(minutes::startProcessing).isInstanceOf(IllegalStateException.class);
//        assertThat(minutes.getStatus()).isEqualTo(status);
//    }
//
//    @ParameterizedTest
//    @EnumSource(value = MinutesStatus.class, names = "PROCESSING", mode = EnumSource.Mode.EXCLUDE)
//    @DisplayName("요약 중이 아니면 완료나 실패로 변경할 수 없다")
//    void finishGeneration_invalidStatus(MinutesStatus status) {
//        // given
//        Minutes minutes = createMinutes(status);
//
//        // when & then
//        assertThatThrownBy(() -> minutes.completeGeneration(CONTENT, SUMMARY))
//                .isInstanceOf(IllegalStateException.class);
//        assertThatThrownBy(() -> minutes.failGeneration(FAILED_AT)).isInstanceOf(IllegalStateException.class);
//        assertThat(minutes.getStatus()).isEqualTo(status);
//        if (status == MinutesStatus.COMPLETED) {
//            assertThat(minutes.getContent()).isEqualTo(CONTENT);
//            assertThat(minutes.getOneLineSummary()).isEqualTo(SUMMARY);
//        }
//    }
//
//    @ParameterizedTest
//    @EnumSource(value = MinutesStatus.class, names = "FAILED", mode = EnumSource.Mode.EXCLUDE)
//    @DisplayName("실패 상태가 아니면 재시도할 수 없다")
//    void retryGeneration_invalidStatus(MinutesStatus status) {
//        // given
//        Minutes minutes = createMinutes(status);
//
//        // when & then
//        assertThatThrownBy(minutes::retryGeneration).isInstanceOf(IllegalStateException.class);
//        assertThat(minutes.getStatus()).isEqualTo(status);
//    }
//
//    @ParameterizedTest
//    @NullAndEmptySource
//    @ValueSource(strings = {" ", "\n\t"})
//    @DisplayName("본문이 없으면 완료할 수 없고 상태와 요약은 변경되지 않는다")
//    void completeGeneration_missingContent(String content) {
//        // given
//        Minutes minutes = createMinutes(MinutesStatus.PROCESSING);
//
//        // when & then
//        assertThatThrownBy(() -> minutes.completeGeneration(content, SUMMARY))
//                .isInstanceOf(IllegalArgumentException.class);
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.PROCESSING);
//        assertThat(minutes.getContent()).isNull();
//        assertThat(minutes.getOneLineSummary()).isNull();
//    }
//
//    @Test
//    @DisplayName("한줄 요약이 255자를 넘으면 본문과 상태도 변경되지 않는다")
//    void completeGeneration_summaryTooLong() {
//        // given
//        Minutes minutes = createMinutes(MinutesStatus.PROCESSING);
//
//        // when & then
//        assertThatThrownBy(() -> minutes.completeGeneration(CONTENT, "가".repeat(256)))
//                .isInstanceOf(IllegalArgumentException.class);
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.PROCESSING);
//        assertThat(minutes.getContent()).isNull();
//        assertThat(minutes.getOneLineSummary()).isNull();
//    }
//
//    @Test
//    @DisplayName("한줄 요약이 없거나 최대 길이여도 본문이 있으면 완료할 수 있다")
//    void completeGeneration_optionalSummary() {
//        // given
//        Minutes withoutSummary = createMinutes(MinutesStatus.PROCESSING);
//        Minutes withMaxSummary = createMinutes(MinutesStatus.PROCESSING);
//        String maxSummary = "가".repeat(255);
//
//        // when
//        withoutSummary.completeGeneration(CONTENT, null);
//        withMaxSummary.completeGeneration(CONTENT, maxSummary);
//
//        // then
//        assertThat(withoutSummary.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
//        assertThat(withoutSummary.getOneLineSummary()).isNull();
//        assertThat(withMaxSummary.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
//        assertThat(withMaxSummary.getOneLineSummary()).isEqualTo(maxSummary);
//    }
//
//    @Test
//    @DisplayName("실패 시각이 없으면 실패 처리하지 않는다")
//    void failGeneration_missingTime() {
//        // given
//        Minutes minutes = createMinutes(MinutesStatus.PROCESSING);
//
//        // when & then
//        assertThatThrownBy(() -> minutes.failGeneration(null)).isInstanceOf(IllegalArgumentException.class);
//        assertThat(minutes.getStatus()).isEqualTo(MinutesStatus.PROCESSING);
//        assertThat(minutes.getFailedAt()).isNull();
//    }
//
//    private Minutes createMinutes(MinutesStatus status) {
//        Minutes minutes = Minutes.builder().meeting(Meeting.builder().build()).build();
//        if (status != MinutesStatus.PENDING) {
//            minutes.startProcessing();
//        }
//        if (status == MinutesStatus.COMPLETED) {
//            minutes.completeGeneration(CONTENT, SUMMARY);
//        } else if (status == MinutesStatus.FAILED) {
//            minutes.failGeneration(FAILED_AT);
//        }
//        return minutes;
//    }
//}
