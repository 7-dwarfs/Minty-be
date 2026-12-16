package sevendwarfs.minty.minty.minutes.repository;

import java.time.LocalDateTime;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;

/**
 * 회의 목록 조립용 회의록 조회 결과 한 행입니다. 회의 ID, 회의록 상태, 배포 시각만 담습니다.
 * JPQL 생성자 표현식(select new)이 이 record를 만들므로 회의록 엔티티 전체를 읽지 않습니다.
 */
public record MinutesOverviewRow(Long meetingId, MinutesStatus status, LocalDateTime publishedAt) {
}
