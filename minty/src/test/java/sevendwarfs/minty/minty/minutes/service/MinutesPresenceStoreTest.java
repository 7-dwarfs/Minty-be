package sevendwarfs.minty.minty.minutes.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import sevendwarfs.minty.minty.minutes.service.MinutesPresenceStore.Entry;

import static org.assertj.core.api.Assertions.assertThat;

class MinutesPresenceStoreTest {

    private MutableClock clock;
    private MinutesPresenceStore store;

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        store = new MinutesPresenceStore(clock);
    }

    @Test
    @DisplayName("두 참여자가 위치를 옮기면 서로의 최신 위치만 보이고 본인은 빠진다")
    void twoMembersMoving() {
        // given
        store.put(10L, 1L, "tab-a", 3, 0);
        store.put(10L, 2L, "tab-b", 3, 5);

        // when
        store.put(10L, 1L, "tab-a", 3, 2);

        // then
        assertThat(store.latestByMember(10L, 1L)).containsOnlyKeys(2L);
        assertThat(store.latestByMember(10L, 1L).get(2L).blockIndex()).isEqualTo(5);
        assertThat(store.latestByMember(10L, 2L).get(1L).blockIndex()).isEqualTo(2);
    }

    @Test
    @DisplayName("위치를 거두면 상대에게 더 이상 보이지 않는다")
    void leaving() {
        // given
        store.put(10L, 1L, "tab-a", 3, 0);

        // when
        store.remove(10L, 1L, "tab-a");

        // then
        assertThat(store.latestByMember(10L, 2L)).isEmpty();
        assertThat(store.meetingCount()).isZero();
    }

    @Test
    @DisplayName("10초가 지나면 만료되고 갱신하면 연장된다")
    void expiry() {
        // given
        store.put(10L, 1L, "tab-a", 3, 0);
        store.put(10L, 3L, "tab-c", 3, 1);

        // when
        clock.advance(Duration.ofSeconds(9));
        store.put(10L, 3L, "tab-c", 3, 1);
        assertThat(store.latestByMember(10L, 2L)).containsOnlyKeys(1L, 3L);
        clock.advance(Duration.ofSeconds(1));

        // then
        assertThat(store.latestByMember(10L, 2L)).containsOnlyKeys(3L);
        clock.advance(Duration.ofSeconds(8));
        assertThat(store.latestByMember(10L, 2L)).containsOnlyKeys(3L);
        clock.advance(Duration.ofSeconds(1));
        assertThat(store.latestByMember(10L, 2L)).isEmpty();
    }

    @Test
    @DisplayName("아무도 다시 요청하지 않아도 정리하면 만료된 회의가 사라진다")
    void cleanupAbandonedMeetings() {
        // given
        store.put(10L, 1L, "tab-a", 3, 0);
        store.put(11L, 2L, "tab-b", 3, 0);
        clock.advance(Duration.ofSeconds(5));
        store.put(11L, 2L, "tab-b", 3, 1);

        // when
        clock.advance(Duration.ofSeconds(5));
        store.cleanup();

        // then
        assertThat(store.meetingCount()).isEqualTo(1);
        assertThat(store.sessionCount(10L)).isZero();
        assertThat(store.sessionCount(11L)).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 회원의 탭이 여러 개면 가장 최근 기록 하나만 돌려준다")
    void latestEntryPerMember() {
        // given
        store.put(10L, 1L, "tab-a", 3, 4);
        store.put(10L, 1L, "tab-b", 3, 9);
        store.put(10L, 1L, "tab-a", 3, 6);

        // when
        Map<Long, Entry> latest = store.latestByMember(10L, 2L);

        // then
        assertThat(latest).hasSize(1);
        assertThat(latest.get(1L).blockIndex()).isEqualTo(6);
    }

    @Test
    @DisplayName("오래된 탭이 위치를 거둬도 새 탭의 기록은 남는다")
    void staleTabWithdrawalKeepsNewerTab() {
        // given
        store.put(10L, 1L, "old-tab", 3, 4);
        store.put(10L, 1L, "new-tab", 3, 9);

        // when
        store.remove(10L, 1L, "old-tab");

        // then
        assertThat(store.latestByMember(10L, 2L).get(1L).blockIndex()).isEqualTo(9);
    }

    @Test
    @DisplayName("다른 회원이 같은 탭 ID를 써도 서로의 기록을 덮거나 지우지 못한다")
    void sameSessionIdDifferentMembers() {
        // given
        store.put(10L, 1L, "tab", 3, 1);
        store.put(10L, 2L, "tab", 3, 2);

        // when
        store.remove(10L, 2L, "tab");

        // then
        assertThat(store.latestByMember(10L, 3L)).containsOnlyKeys(1L);
        assertThat(store.latestByMember(10L, 3L).get(1L).blockIndex()).isEqualTo(1);
    }

    @Test
    @DisplayName("회의가 다르면 기록이 섞이지 않는다")
    void separateMeetings() {
        // given
        store.put(10L, 1L, "tab", 3, 1);

        // then
        assertThat(store.latestByMember(11L, 2L)).isEmpty();
    }

    @Test
    @DisplayName("한 회원이 탭을 상한 넘게 만들면 그 회원의 가장 오래된 탭부터 밀려난다")
    void perMemberCapEvictsOldest() {
        // given
        for (int i = 0; i < MinutesPresenceStore.MAX_SESSIONS_PER_MEMBER; i++) {
            store.put(10L, 1L, "tab-" + i, 1, i);
        }

        // when
        store.put(10L, 1L, "tab-new", 1, 99);

        // then
        assertThat(store.sessionCount(10L)).isEqualTo(MinutesPresenceStore.MAX_SESSIONS_PER_MEMBER);
        for (int i = 1; i < MinutesPresenceStore.MAX_SESSIONS_PER_MEMBER; i++) {
            store.remove(10L, 1L, "tab-" + i);
        }
        assertThat(store.sessionCount(10L)).isEqualTo(1);
        assertThat(store.latestByMember(10L, 2L).get(1L).blockIndex()).isEqualTo(99);
    }

    @Test
    @DisplayName("한 회원이 탭을 마구 만들어도 다른 회원의 기록은 밀려나지 않는다")
    void perMemberCapKeepsOthers() {
        // given
        store.put(10L, 2L, "tab-b", 1, 7);

        // when
        for (int i = 0; i < MinutesPresenceStore.MAX_SESSIONS_PER_MEETING * 2; i++) {
            store.put(10L, 1L, "flood-" + i, 1, 0);
        }
        store.put(10L, 3L, "tab-c", 1, 8);

        // then
        assertThat(store.sessionCount(10L)).isEqualTo(MinutesPresenceStore.MAX_SESSIONS_PER_MEMBER + 2);
        assertThat(store.latestByMember(10L, 9L)).containsOnlyKeys(1L, 2L, 3L);
    }

    @Test
    @DisplayName("이미 있는 탭을 갱신하면 같은 회원의 다른 탭이 밀려나지 않는다")
    void perMemberCapUpdateKeepsSessions() {
        // given
        for (int i = 0; i < MinutesPresenceStore.MAX_SESSIONS_PER_MEMBER; i++) {
            store.put(10L, 1L, "tab-" + i, 1, i);
        }

        // when
        store.put(10L, 1L, "tab-0", 1, 50);

        // then
        assertThat(store.sessionCount(10L)).isEqualTo(MinutesPresenceStore.MAX_SESSIONS_PER_MEMBER);
        assertThat(store.latestByMember(10L, 2L).get(1L).blockIndex()).isEqualTo(50);
    }

    @Test
    @DisplayName("서로 다른 회의가 동시에 들어와도 회의 수 상한을 넘지 않는다")
    void meetingCapHoldsUnderConcurrency() throws Exception {
        for (int round = 0; round < 50; round++) {
            // given
            MinutesPresenceStore bounded = new MinutesPresenceStore(clock);
            for (long meetingId = 0; meetingId < MinutesPresenceStore.MAX_MEETINGS - 2; meetingId++) {
                bounded.put(meetingId, 1L, "tab", 1, 0);
            }
            int threads = 16;
            CountDownLatch start = new CountDownLatch(1);
            ExecutorService executor = Executors.newFixedThreadPool(threads);
            List<Future<?>> futures = new ArrayList<>();

            // when
            for (int i = 0; i < threads; i++) {
                long meetingId = 10_000L + i;
                futures.add(executor.submit(() -> {
                    start.await();
                    bounded.put(meetingId, 1L, "tab", 1, 0);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
            executor.shutdown();

            // then
            assertThat(bounded.meetingCount()).isEqualTo(MinutesPresenceStore.MAX_MEETINGS);
        }
    }

    @Test
    @DisplayName("자리가 가득 찬 뒤 회의가 비면 그 자리를 다른 회의가 쓸 수 있다")
    void meetingSlotReleased() {
        // given
        for (long meetingId = 0; meetingId < MinutesPresenceStore.MAX_MEETINGS; meetingId++) {
            store.put(meetingId, 1L, "tab", 1, 0);
        }
        store.put(5_000L, 1L, "tab", 1, 0);
        assertThat(store.contains(5_000L, 1L, "tab")).isFalse();

        // when
        store.remove(0L, 1L, "tab");
        store.put(5_000L, 1L, "tab", 1, 0);

        // then
        assertThat(store.meetingCount()).isEqualTo(MinutesPresenceStore.MAX_MEETINGS);
        assertThat(store.contains(5_000L, 1L, "tab")).isTrue();
    }

    @Test
    @DisplayName("먼저 도착해 멈춘 요청이 나중 요청의 최신 위치를 되돌리지 못한다")
    void delayedHeartbeatKeepsNewerPosition() throws Exception {
        // given
        BlockingClock blockingClock = new BlockingClock();
        MinutesPresenceStore ordered = new MinutesPresenceStore(blockingClock);
        ordered.put(10L, 1L, "tab-a", 1, 0);
        ordered.put(10L, 1L, "tab-b", 1, 5);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // when
        blockingClock.arm();
        Future<?> delayed = executor.submit(() -> ordered.put(10L, 1L, "tab-a", 1, 7));
        assertThat(blockingClock.entered.await(5, TimeUnit.SECONDS)).isTrue();
        Future<?> newer = executor.submit(() -> ordered.put(10L, 1L, "tab-a", 1, 9));
        blockingClock.release.countDown();
        delayed.get(5, TimeUnit.SECONDS);
        newer.get(5, TimeUnit.SECONDS);
        executor.shutdown();

        // then
        assertThat(ordered.latestByMember(10L, 2L).get(1L).blockIndex()).isEqualTo(9);
    }

    @Test
    @DisplayName("먼저 도착해 멈춘 갱신이 있어도 퇴출 대상은 실제 저장 순서의 가장 오래된 탭이다")
    void delayedHeartbeatKeepsEvictionOrder() throws Exception {
        // given
        BlockingClock blockingClock = new BlockingClock();
        MinutesPresenceStore ordered = new MinutesPresenceStore(blockingClock);
        for (int i = 0; i < MinutesPresenceStore.MAX_SESSIONS_PER_MEMBER; i++) {
            ordered.put(10L, 1L, "tab-" + i, 1, i);
        }
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // when
        blockingClock.arm();
        Future<?> refresh = executor.submit(() -> ordered.put(10L, 1L, "tab-0", 1, 50));
        assertThat(blockingClock.entered.await(5, TimeUnit.SECONDS)).isTrue();
        Future<?> added = executor.submit(() -> ordered.put(10L, 1L, "tab-new", 1, 60));
        blockingClock.release.countDown();
        refresh.get(5, TimeUnit.SECONDS);
        added.get(5, TimeUnit.SECONDS);
        executor.shutdown();

        // then
        assertThat(ordered.contains(10L, 1L, "tab-0")).isTrue();
        assertThat(ordered.contains(10L, 1L, "tab-1")).isFalse();
        assertThat(ordered.contains(10L, 1L, "tab-new")).isTrue();
    }

    @Test
    @DisplayName("회의당 탭 수와 회의 수는 상한을 넘지 않는다")
    void bounded() {
        // given
        for (int i = 0; i < MinutesPresenceStore.MAX_SESSIONS_PER_MEETING + 20; i++) {
            store.put(10L, (long) i, "tab", 1, 0);
        }
        for (long meetingId = 100; meetingId < 100 + MinutesPresenceStore.MAX_MEETINGS + 20; meetingId++) {
            store.put(meetingId, 1L, "tab", 1, 0);
        }

        // then
        assertThat(store.sessionCount(10L)).isEqualTo(MinutesPresenceStore.MAX_SESSIONS_PER_MEETING);
        assertThat(store.meetingCount()).isEqualTo(MinutesPresenceStore.MAX_MEETINGS);
    }

    private static final class BlockingClock extends Clock {

        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        private final AtomicBoolean armed = new AtomicBoolean();

        void arm() {
            armed.set(true);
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
            if (armed.compareAndSet(true, false)) {
                entered.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return Instant.parse("2026-12-15T05:00:00Z");
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-12-15T05:00:00Z");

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
