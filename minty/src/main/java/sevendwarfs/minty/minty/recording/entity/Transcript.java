package sevendwarfs.minty.minty.recording.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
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

/**
 * 녹음 하나를 텍스트로 바꾼(STT) 결과입니다. transcripts 테이블.
 * 녹음 하나에 하나만 있고, 변환이 끝나면(COMPLETED) 회의 전문을 content에 한 덩어리로 저장합니다.
 * - sttJobId는 STT 워커가 돌려준 작업 번호이며, 서버가 다시 켜져도 이 번호로 결과를 이어서 조회합니다.
 * - failedAt은 마지막으로 실패한 시각이며 FAILED일 때만 있습니다. retryCount는 다시 시도한 횟수입니다.
 * 상태 사이의 규칙은 DB CHECK 제약에 있습니다.
 */
@Entity
@Table(name = "transcripts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_transcripts_recording", columnNames = "recording_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transcript {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recording_id", nullable = false)
    private Recording recording;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TranscriptStatus status;

    // 변환이 끝나기 전이나 실패하면 NULL이다.
    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @Column(length = 64)
    private String sttJobId;

    private LocalDateTime failedAt;

    @Column(nullable = false)
    private Integer retryCount;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 회의가 끝나 변환을 기다릴 때 만든다. 상태는 PENDING, 다시 시도한 횟수는 0으로 시작한다.
    @Builder
    private Transcript(Recording recording) {
        this.recording = recording;
        this.status = TranscriptStatus.PENDING;
        this.retryCount = 0;
    }
}
