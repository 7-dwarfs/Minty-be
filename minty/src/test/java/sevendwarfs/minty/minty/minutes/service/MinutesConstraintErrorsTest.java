package sevendwarfs.minty.minty.minutes.service;

import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;

import static org.assertj.core.api.Assertions.assertThat;

class MinutesConstraintErrorsTest {

    @Test
    @DisplayName("제약 이름이 없는 무결성 위반은 충돌로 바꾸지 않는다")
    void translate_unnamed() {
        // given
        var exception = new DataIntegrityViolationException("실패",
                new ConstraintViolationException("실패", new SQLException(), (String) null));

        // when
        var translated = MinutesConstraintErrors.translate(exception);

        // then
        assertThat(translated).isSameAs(exception);
    }

    @Test
    @DisplayName("CHECK와 외래 키 위반은 충돌로 바꾸지 않는다")
    void translate_otherConstraint() {
        // given
        var exception = violation("CK_MINUTES_COMPLETED_CONTENT");

        // when
        var translated = MinutesConstraintErrors.translate(exception);

        // then
        assertThat(translated).isSameAs(exception);
    }

    @Test
    @DisplayName("알려진 두 UNIQUE 제약만 대소문자를 무시하고 충돌로 바꾼다")
    void translate_knownConstraints() {
        // given & when
        var revision = MinutesConstraintErrors.translate(violation("PUBLIC.UK_MINUTES_REVISIONS_NO_INDEX_1"));
        var comment = MinutesConstraintErrors.translate(violation("PUBLIC.UK_MINUTES_COMMENTS_ANCHOR_INDEX_2"));

        // then
        assertThat(((MinutesException) revision).getErrorCode()).isEqualTo(MinutesErrorCode.MINUTES_EDIT_CONFLICT);
        assertThat(((MinutesException) comment).getErrorCode()).isEqualTo(MinutesErrorCode.MINUTES_COMMENT_DUPLICATED);
    }

    private DataIntegrityViolationException violation(String name) {
        return new DataIntegrityViolationException("실패",
                new ConstraintViolationException("실패", new SQLException(), name));
    }
}
