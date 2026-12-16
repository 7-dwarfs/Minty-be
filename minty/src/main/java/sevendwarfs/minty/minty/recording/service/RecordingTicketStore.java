package sevendwarfs.minty.minty.recording.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 녹음 입장권을 메모리에 보관합니다.
 * 브라우저의 WebSocket은 Authorization 헤더를 붙일 수 없어서, 로그인한 HTTP 요청으로 짧게 쓰는 입장권을 받고
 * WebSocket의 START에서 그 입장권을 냅니다. 서버 한 대만 쓰는 지금은 메모리로 충분하고,
 * 서버를 여러 대로 늘리면 Redis 같은 공용 저장소로 옮겨야 합니다.
 */
@Component
public class RecordingTicketStore {

    public static final Duration TICKET_TTL = Duration.ofSeconds(30);

    private static final int TICKET_BYTES = 32;

    private final Map<String, RecordingTicket> tickets = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    public RecordingTicketStore() {
        this(Clock.systemDefaultZone());
    }

    RecordingTicketStore(Clock clock) {
        this.clock = clock;
    }

    public RecordingTicket issue(Long recordingId, Long meetingId, Long memberId, String filePath) {
        RecordingTicket ticket = new RecordingTicket(newTicketValue(), recordingId, meetingId, memberId, filePath,
            clock.instant().plus(TICKET_TTL));
        tickets.put(ticket.value(), ticket);
        return ticket;
    }

    // 꺼내는 순간 지워서 같은 입장권을 두 번 쓸 수 없게 한다. 만료 여부는 호출한 쪽이 isExpired로 확인한다.
    public Optional<RecordingTicket> consume(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(tickets.remove(value));
    }

    // 쓰이지 않고 만료된 입장권을 지우고 돌려준다. 호출한 쪽이 그 녹음을 끝난 녹음으로 표시한다.
    public List<RecordingTicket> removeExpired() {
        Instant now = clock.instant();
        List<RecordingTicket> expired = new ArrayList<>();
        for (RecordingTicket ticket : tickets.values()) {
            if (ticket.isExpired(now) && tickets.remove(ticket.value(), ticket)) {
                expired.add(ticket);
            }
        }
        return expired;
    }

    public Instant now() {
        return clock.instant();
    }

    // UUID보다 길고 예측하기 어려운 값. URL·JSON에 그대로 넣을 수 있게 URL-safe Base64로 만든다.
    private String newTicketValue() {
        byte[] bytes = new byte[TICKET_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
