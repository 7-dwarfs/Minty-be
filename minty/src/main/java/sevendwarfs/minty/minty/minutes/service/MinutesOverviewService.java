package sevendwarfs.minty.minty.minutes.service;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MinutesOverviewRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesOverviewRow;

/**
 * 회의 목록 조립용으로 회의별 회의록 상태와 배포 여부를 한 번에 제공합니다.
 * - 서버 안의 서비스만 부릅니다. 공개 API가 아닙니다.
 * - 목록 담당(overview)이 필터와 접근 범위를 정한 현재 페이지의 회의 ID만 넘깁니다.
 *   이 서비스는 그 범위를 믿고 권한을 다시 검사하지 않습니다.
 * - 회의 기록 열람(GET /minutes)과 PDF 내보내기는 각 API가 권한을 따로 다시 검사합니다.
 * - 회의록 상태(생성)와 배포 여부(배포)는 서로 다른 값이라 하나로 합치지 않습니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesOverviewService {

    // 회의록 행은 회의가 끝날 때 생기므로 예정·진행 중인 회의에는 행이 없다.
    private static final MinutesOverview NO_MINUTES = new MinutesOverview(null, false);

    private final MinutesOverviewRepository minutesOverviewRepository;

    public Map<Long, MinutesOverview> findByMeetingIds(Collection<Long> meetingIds) {
        if (meetingIds == null || meetingIds.isEmpty()) {
            return Map.of();
        }
        // 같은 ID를 IN 조건에 두 번 넣지 않고, 결과 Map은 넘겨받은 순서를 따른다.
        List<Long> distinctMeetingIds = meetingIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinctMeetingIds.isEmpty()) {
            return Map.of();
        }
        // 회의 하나에 회의록은 하나(uk_minutes_meeting)이므로 회의 ID가 겹치는 행은 없다.
        Map<Long, MinutesOverviewRow> rowsByMeetingId = minutesOverviewRepository
                .findAllOverviewByMeetingIds(distinctMeetingIds).stream()
                .collect(Collectors.toMap(MinutesOverviewRow::meetingId, Function.identity()));

        Map<Long, MinutesOverview> overviews = new LinkedHashMap<>();
        for (Long meetingId : distinctMeetingIds) {
            MinutesOverviewRow row = rowsByMeetingId.get(meetingId);
            overviews.put(meetingId, row == null
                    ? NO_MINUTES
                    : new MinutesOverview(row.status(), row.publishedAt() != null));
        }
        return Collections.unmodifiableMap(overviews);
    }

    /**
     * 목록 행 하나에 붙일 회의록 값입니다.
     * 회의록 행이 없으면 minuteStatus는 null, minutesPublished는 false입니다.
     */
    public record MinutesOverview(MinutesStatus minuteStatus, boolean minutesPublished) {
    }
}
