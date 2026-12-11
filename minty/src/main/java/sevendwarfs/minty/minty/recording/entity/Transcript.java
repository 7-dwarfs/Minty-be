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
 * 녹음 하나에 하나만 있고, 변환이 끝나면(DONE) 구간별 텍스트가 TranscriptSegment에 쌓입니다.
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

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 상태는 PROCESSING으로 시작한다. DB 기본값이 없어 정한 가정이다(ERD 6절).
    @Builder
    private Transcript(Recording recording) {
        this.recording = recording;
        this.status = TranscriptStatus.PROCESSING;
    }
}
