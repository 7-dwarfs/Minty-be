package sevendwarfs.minty.minty.minutes.service;

import java.util.Locale;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;

public final class MinutesConstraintErrors {

    private MinutesConstraintErrors() {
    }

    public static RuntimeException translate(DataIntegrityViolationException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException violation && violation.getConstraintName() != null) {
                String name = violation.getConstraintName().toLowerCase(Locale.ROOT);
                if (name.contains("uk_minutes_revisions_no")) {
                    return new MinutesException(MinutesErrorCode.MINUTES_EDIT_CONFLICT);
                }
                if (name.contains("uk_minutes_comments_anchor")) {
                    return new MinutesException(MinutesErrorCode.MINUTES_COMMENT_DUPLICATED);
                }
            }
            cause = cause.getCause();
        }
        return exception;
    }
}
