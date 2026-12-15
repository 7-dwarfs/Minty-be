package sevendwarfs.minty.minty.recording.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
import sevendwarfs.minty.minty.meeting.entity.Meeting;

/**
 * 회의 녹음 파일입니다. recordings 테이블.
 * 파일 자체가 아니라 저장 위치(filePath)와 길이(초)를 저장합니다.
 * 회의 하나에 녹음이 여러 개일 수 있습니다. 연결이 끊겼다 다시 녹음하면 새 녹음이 생기고, 순서는 createdAt입니다.
 * endedAt은 녹음을 마친 시각이며, 비어 있으면 아직 받는 중입니다.
 */
@Entity
@Table(name = "recordings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Recording {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id", nullable = false)
    private Meeting meeting;

    @Column(nullable = false, length = 500)
    private String filePath;

    private Integer durationSeconds;

    private LocalDateTime endedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private Recording(Meeting meeting, String filePath, Integer durationSeconds) {
        this.meeting = meeting;
        this.filePath = filePath;
        this.durationSeconds = durationSeconds;
    }
}
