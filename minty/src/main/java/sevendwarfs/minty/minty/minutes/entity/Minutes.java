package sevendwarfs.minty.minty.minutes.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

/**
 * 회의록입니다. minutes 테이블. 회의 하나에 하나이며, Notion 같은 문서 하나로 다룹니다.
 * - content는 문서 전체(TipTap JSON)입니다. 요약이 끝나기 전에는 비어 있고, COMPLETED이면 반드시 있습니다.
 * - failedAt은 현재 요약 시도가 실패한 시각이며 FAILED일 때만 있습니다.
 * - version은 동시 수정 확인용 번호로 0부터 시작합니다.
 * - lastEditor는 마지막으로 저장한 참여자, unrecordedSince는 아직 수정 기록으로 남기지 않은 수정의 첫 저장 시각입니다.
 * - publishedAt·publishedBy는 배포 정보입니다(호스트만, 되돌릴 수 없음).
 * 상태 사이의 규칙은 DB CHECK 제약에 있습니다.
 */
@Entity
@Table(name = "minutes", uniqueConstraints = {
        @UniqueConstraint(name = "uk_minutes_meeting", columnNames = "meeting_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Minutes {

    private static final int MAX_ONE_LINE_SUMMARY_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id", nullable = false)
    private Meeting meeting;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MinutesStatus status;

    private LocalDateTime failedAt;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @Column(length = MAX_ONE_LINE_SUMMARY_LENGTH)
    private String oneLineSummary;

    @Column(nullable = false)
    private Integer version;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_editor_id")
    private MeetingParticipant lastEditor;

    private LocalDateTime unrecordedSince;

    private LocalDateTime publishedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "published_by_id")
    private MeetingParticipant publishedBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 회의가 끝나 요약을 기다릴 때 만든다. 상태는 PENDING, 버전은 0으로 시작한다.
    @Builder
    private Minutes(Meeting meeting) {
        this.meeting = meeting;
        this.status = MinutesStatus.PENDING;
        this.version = 0;
    }

    public void startProcessing() {
        validateStatus(MinutesStatus.PENDING);
        this.status = MinutesStatus.PROCESSING;
    }

    public void completeGeneration(String content, String oneLineSummary) {
        validateStatus(MinutesStatus.PROCESSING);
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("요약을 완료하려면 회의록 본문이 필요합니다.");
        }
        if (oneLineSummary != null && oneLineSummary.length() > MAX_ONE_LINE_SUMMARY_LENGTH) {
            throw new IllegalArgumentException("한줄 요약은 255자 이하여야 합니다.");
        }
        this.content = content;
        this.oneLineSummary = oneLineSummary;
        this.failedAt = null;
        this.status = MinutesStatus.COMPLETED;
    }

    public void failGeneration(LocalDateTime failedAt) {
        validateStatus(MinutesStatus.PROCESSING);
        if (failedAt == null) {
            throw new IllegalArgumentException("요약 실패 시각이 필요합니다.");
        }
        this.failedAt = failedAt;
        this.content = null;
        this.oneLineSummary = null;
        this.status = MinutesStatus.FAILED;
    }

    // 재시도를 대기열에 넣기 전에 이전 시도의 실패 시각을 비운다.
    public void retryGeneration() {
        validateStatus(MinutesStatus.FAILED);
        this.failedAt = null;
        this.status = MinutesStatus.PENDING;
    }

    private void validateStatus(MinutesStatus expectedStatus) {
        if (status != expectedStatus) {
            throw new IllegalStateException("회의록 상태가 " + expectedStatus + "이어야 합니다. 현재 상태=" + status);
        }
    }
}
