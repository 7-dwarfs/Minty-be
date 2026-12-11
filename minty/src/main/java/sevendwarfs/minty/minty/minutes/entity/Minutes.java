package sevendwarfs.minty.minty.minutes.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "minutes", uniqueConstraints = @UniqueConstraint(name = "uk_minutes_meeting", columnNames = "meeting_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Minutes {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    private LocalDateTime failedAt;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @Column(length = 255)
    private String oneLineSummary;

    @Version
    @Column(nullable = false)
    private int version;

    private Long lastEditorId;

    private LocalDateTime unrecordedSince;

    private LocalDateTime publishedAt;

    private Long publishedById;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static Minutes create(Long meetingId) {
        Minutes minutes = new Minutes();
        minutes.meetingId = meetingId;
        minutes.status = Status.PENDING;
        return minutes;
    }

    @PrePersist
    private void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    private void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum Status {
        PENDING,
        PROCESSING,
        COMPLETED,
        FAILED
    }
}
