package sevendwarfs.minty.minty.recording.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RecordingTicketStoreTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-12-15T05:00:00Z");

    private final MutableClock clock = new MutableClock(ISSUED_AT);
    private final RecordingTicketStore store = new RecordingTicketStore(clock);

    @Test
    @DisplayName("입장권은 한 번만 꺼낼 수 있다")
    void consume_onlyOnce() {
        // given
        RecordingTicket ticket = store.issue(1L, 12L, 3L, "meeting-12/a.webm");

        // when
        boolean first = store.consume(ticket.value()).isPresent();
        boolean second = store.consume(ticket.value()).isPresent();

        // then
        assertThat(first).isTrue();
        assertThat(second).isFalse();
    }

    @Test
    @DisplayName("30초가 지난 입장권은 만료로 보고, 정리할 때 함께 돌려준다")
    void removeExpired_afterTtl() {
        // given
        RecordingTicket ticket = store.issue(1L, 12L, 3L, "meeting-12/a.webm");
        clock.advance(Duration.ofSeconds(29));
        assertThat(store.removeExpired()).isEmpty();

        // when
        clock.advance(Duration.ofSeconds(1));
        List<RecordingTicket> expired = store.removeExpired();

        // then
        assertThat(ticket.isExpired(clock.instant())).isTrue();
        assertThat(expired).extracting(RecordingTicket::recordingId).containsExactly(1L);
        assertThat(store.consume(ticket.value())).isEmpty();
    }

    @Test
    @DisplayName("없는 값이나 빈 값으로는 입장권을 꺼낼 수 없다")
    void consume_unknown() {
        assertThat(store.consume(null)).isEmpty();
        assertThat(store.consume("")).isEmpty();
        assertThat(store.consume("unknown")).isEmpty();
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Seoul");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
