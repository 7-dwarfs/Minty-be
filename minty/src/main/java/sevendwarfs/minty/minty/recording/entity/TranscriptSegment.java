package sevendwarfs.minty.minty.recording.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 발화 하나(STT 구간별 텍스트)입니다. transcript_segments 테이블.
 * 녹음 시작부터의 위치(startMs~endMs)와 텍스트를 저장합니다. MVP는 화자를 나누지 않아 화자 정보가 없습니다.
 * AI 회의록은 변환이 끝난 회의 내용의 발화를 startMs 순으로 읽어 만듭니다.
 */
@Entity
@Table(name = "transcript_segments", indexes = {
        @Index(name = "idx_transcript_segments_start", columnList = "transcript_id, start_ms")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TranscriptSegment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transcript_id", nullable = false)
    private Transcript transcript;

    @Column(nullable = false)
    private Integer startMs;

    @Column(nullable = false)
    private Integer endMs;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private TranscriptSegment(Transcript transcript, Integer startMs, Integer endMs, String content) {
        this.transcript = transcript;
        this.startMs = startMs;
        this.endMs = endMs;
        this.content = content;
    }
}
