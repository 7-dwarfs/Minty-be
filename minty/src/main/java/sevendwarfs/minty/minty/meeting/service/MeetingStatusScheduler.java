package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;

/**
 * 시간이 된 회의의 상태를 바꾸는 주기 작업입니다.
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
public class MeetingStatusScheduler {

    private static final long INITIAL_DELAY_MILLIS = 10_000;
    private static final long RUN_INTERVAL_MILLIS = 60_000;
    // 주최자가 시작하고 끝내지 않은 회의를 종료 시각에서 얼마나 더 기다린 뒤 종료할지
    private static final long ABANDONED_GRACE_HOURS = 1;

    private final MeetingRepository meetingRepository;

    // 종료를 먼저 처리해야 이미 끝난 예정 회의가 진행 중을 거치지 않고 바로 종료된다.
    @Scheduled(initialDelay = INITIAL_DELAY_MILLIS, fixedDelay = RUN_INTERVAL_MILLIS)
    public void updateMeetingStatuses() {
        LocalDateTime now = LocalDateTime.now();
        int endedCount = meetingRepository.endUnstartedMeetings(now)
            + meetingRepository.endAbandonedMeetings(now.minusHours(ABANDONED_GRACE_HOURS),
                now.toLocalDate().atStartOfDay());
        int startedCount = meetingRepository.startScheduledMeetings(now);
        if (endedCount > 0 || startedCount > 0) {
            log.info("Meeting statuses updated. started={}, ended={}", startedCount, endedCount);
        }
    }
}
