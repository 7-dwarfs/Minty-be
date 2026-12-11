package sevendwarfs.minty.minty.minutes.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 생성한 회의록과 처리 상태의 저장 모델 초안입니다.
 */
@Entity
@Table(name = "minutes", uniqueConstraints = {
        @UniqueConstraint(name = "uk_minutes_meeting", columnNames = "meeting_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Minutes extends MinutesTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MinutesStatus status;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @Version
    @Column(nullable = false, columnDefinition = "INT DEFAULT 0")
    private Integer version = 0;

    @Column(name = "last_editor_id")
    private Long lastEditorId;

    public static Minutes create(Long meetingId, MinutesStatus status, String content, Long lastEditorId) {
        Minutes entity = new Minutes();
        entity.meetingId = meetingId;
        if (status == MinutesStatus.COMPLETED) {
            entity.completeGeneration(content);
        } else {
            entity.status = status;
            entity.content = content;
        }
        entity.lastEditorId = lastEditorId;
        return entity;
    }

    public void completeGeneration(String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("완료된 회의록에는 문서가 필요합니다.");
        }
        this.content = content;
        this.status = MinutesStatus.COMPLETED;
    }

    public void failGeneration() {
        this.status = MinutesStatus.FAILED;
    }
}

