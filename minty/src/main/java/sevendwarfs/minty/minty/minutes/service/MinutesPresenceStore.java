package sevendwarfs.minty.minty.minutes.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * 편집 위치를 짧게만 기억하는 서버 메모리 저장소입니다. 문서 내용은 담지 않으며 DB에 쓰지 않습니다.
 */
@Component
public class MinutesPresenceStore {

    static final Duration TTL = Duration.ofSeconds(10);
    static final int MAX_MEETINGS = 1_000;
    static final int MAX_SESSIONS_PER_MEETING = 100;
    static final int MAX_SESSIONS_PER_MEMBER = 5;
    private static final long CLEANUP_PERIOD_SECONDS = 5;

    private final Clock clock;
    private final ConcurrentHashMap<Long, ConcurrentHashMap<SessionKey, Entry>> meetings = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicInteger meetingSlots = new AtomicInteger();
    private ScheduledExecutorService cleaner;

    public MinutesPresenceStore(Clock koreaClock) {
        this.clock = koreaClock;
    }

    @PostConstruct
    void startCleaner() {
        cleaner = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "minutes-presence-cleaner");
            thread.setDaemon(true);
            return thread;
        });
        cleaner.scheduleWithFixedDelay(this::cleanup, CLEANUP_PERIOD_SECONDS, CLEANUP_PERIOD_SECONDS,
                TimeUnit.SECONDS);
    }

    @PreDestroy
    void stopCleaner() {
        if (cleaner != null) {
            cleaner.shutdownNow();
        }
    }

    public void put(Long meetingId, Long memberId, String sessionId, int version, int blockIndex) {
        SessionKey key = new SessionKey(memberId, sessionId);
        // 시각과 순서 번호는 회의별 잠금 안에서 정해야 저장 순서와 어긋나지 않는다.
        meetings.compute(meetingId, (id, sessions) -> {
            if (sessions == null && !reserveMeetingSlot()) {
                return null;
            }
            Instant now = clock.instant();
            ConcurrentHashMap<SessionKey, Entry> target = sessions == null ? new ConcurrentHashMap<>() : sessions;
            pruneExpired(target, now);
            if (!target.containsKey(key)) {
                evictOldestIfMemberFull(target, memberId);
            }
            if (target.containsKey(key) || target.size() < MAX_SESSIONS_PER_MEETING) {
                target.put(key, new Entry(version, blockIndex, now, sequence.incrementAndGet()));
            }
            return settle(target);
        });
    }

    public void remove(Long meetingId, Long memberId, String sessionId) {
        SessionKey key = new SessionKey(memberId, sessionId);
        meetings.computeIfPresent(meetingId, (id, sessions) -> {
            sessions.remove(key);
            pruneExpired(sessions, clock.instant());
            return settle(sessions);
        });
    }

    public Map<Long, Entry> latestByMember(Long meetingId, Long excludedMemberId) {
        Map<Long, Entry> latest = new HashMap<>();
        Map<SessionKey, Entry> sessions = meetings.get(meetingId);
        if (sessions == null) {
            return latest;
        }
        Instant now = clock.instant();
        sessions.forEach((key, entry) -> {
            if (key.memberId().equals(excludedMemberId) || isExpired(entry, now)) {
                return;
            }
            latest.merge(key.memberId(), entry, (a, b) -> a.sequence() >= b.sequence() ? a : b);
        });
        return latest;
    }

    void cleanup() {
        for (Long meetingId : new ArrayList<>(meetings.keySet())) {
            meetings.computeIfPresent(meetingId, (id, sessions) -> {
                pruneExpired(sessions, clock.instant());
                return settle(sessions);
            });
        }
    }

    int meetingCount() {
        return meetings.size();
    }

    boolean contains(Long meetingId, Long memberId, String sessionId) {
        Map<SessionKey, Entry> sessions = meetings.get(meetingId);
        return sessions != null && sessions.containsKey(new SessionKey(memberId, sessionId));
    }

    int sessionCount(Long meetingId) {
        Map<SessionKey, Entry> sessions = meetings.get(meetingId);
        return sessions == null ? 0 : sessions.size();
    }

    // 한 회원이 탭 ID를 마구 만들어도 다른 회원의 자리를 막지 못하게 한다.
    private static void evictOldestIfMemberFull(Map<SessionKey, Entry> sessions, Long memberId) {
        SessionKey oldest = null;
        int count = 0;
        for (Map.Entry<SessionKey, Entry> item : sessions.entrySet()) {
            if (!item.getKey().memberId().equals(memberId)) {
                continue;
            }
            count++;
            if (oldest == null || item.getValue().sequence() < sessions.get(oldest).sequence()) {
                oldest = item.getKey();
            }
        }
        if (count >= MAX_SESSIONS_PER_MEMBER) {
            sessions.remove(oldest);
        }
    }

    // 맵 크기를 읽고 넣는 사이에 다른 회의가 끼어들지 못하도록 자리를 먼저 예약한다.
    private boolean reserveMeetingSlot() {
        int current;
        do {
            current = meetingSlots.get();
            if (current >= MAX_MEETINGS) {
                return false;
            }
        } while (!meetingSlots.compareAndSet(current, current + 1));
        return true;
    }

    private ConcurrentHashMap<SessionKey, Entry> settle(ConcurrentHashMap<SessionKey, Entry> sessions) {
        if (sessions.isEmpty()) {
            meetingSlots.decrementAndGet();
            return null;
        }
        return sessions;
    }

    private static void pruneExpired(Map<SessionKey, Entry> sessions, Instant now) {
        sessions.values().removeIf(entry -> isExpired(entry, now));
    }

    private static boolean isExpired(Entry entry, Instant now) {
        return !now.isBefore(entry.seenAt().plus(TTL));
    }

    private record SessionKey(Long memberId, String sessionId) {
    }

    public record Entry(int version, int blockIndex, Instant seenAt, long sequence) {
    }
}
