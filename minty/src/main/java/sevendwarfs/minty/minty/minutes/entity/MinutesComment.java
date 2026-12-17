package sevendwarfs.minty.minty.minutes.entity;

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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

/**
 * 회의록 의견입니다. minutes_comments 테이블.
 * - 원 의견은 문서 안 comment 표시의 commentId를 anchorId로 가지고, 의견을 단 글을 quotedText(500자까지)로 가집니다.
 * - 답글은 parent에 원 의견을 가리키고 anchorId·quotedText가 없습니다.
 * - 작성자는 회원이 아니라 그 회의의 참여자입니다.
 * - 삭제하면 deletedAt만 채우고 행은 남깁니다.
 */
@Entity
@Table(name = "minutes_comments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_minutes_comments_anchor", columnNames = {"minutes_id", "anchor_id"})
}, indexes = {
        @Index(name = "idx_minutes_comments_minutes", columnList = "minutes_id, created_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MinutesComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "minutes_id", nullable = false)
    private Minutes minutes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private MeetingParticipant author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private MinutesComment parent;

    @Column(length = 36)
    private String anchorId;

    @Column(length = 500)
    private String quotedText;

    @Column(nullable = false, length = 2000)
    private String content;

    private LocalDateTime deletedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private MinutesComment(Minutes minutes, MeetingParticipant author, MinutesComment parent, String anchorId,
            String quotedText, String content) {
        this.minutes = minutes;
        this.author = author;
        this.parent = parent;
        this.anchorId = anchorId;
        this.quotedText = quotedText;
        this.content = content;
    }

    public static MinutesComment root(Minutes minutes, MeetingParticipant author, String anchorId,
            String quotedText, String content) {
        if (anchorId == null || !UUID.fromString(anchorId).toString().equalsIgnoreCase(anchorId)
                || quotedText == null || quotedText.length() > 500) {
            throw new IllegalArgumentException("원 의견에는 고정점과 인용문이 필요합니다.");
        }
        requireValid(minutes, author, content);
        return MinutesComment.builder()
                .minutes(minutes)
                .author(author)
                .anchorId(UUID.fromString(anchorId).toString())
                .quotedText(quotedText)
                .content(content)
                .build();
    }

    public static MinutesComment reply(Minutes minutes, MeetingParticipant author, MinutesComment parent,
            String content) {
        if (parent == null || parent.getParent() != null || parent.getDeletedAt() != null || minutes == null
                || (parent.getMinutes() != minutes && (minutes.getId() == null
                        || !Objects.equals(parent.getMinutes().getId(), minutes.getId())))) {
            throw new IllegalArgumentException("같은 회의록의 삭제되지 않은 원 의견에만 답글을 쓸 수 있습니다.");
        }
        requireValid(minutes, author, content);
        return MinutesComment.builder()
                .minutes(minutes)
                .author(author)
                .parent(parent)
                .content(content)
                .build();
    }

    private static void requireValid(Minutes minutes, MeetingParticipant author, String content) {
        if (minutes == null || author == null) {
            throw new IllegalArgumentException("회의록과 작성자가 필요합니다.");
        }
        if (content == null || content.isBlank() || content.length() > 2000) {
            throw new IllegalArgumentException("의견은 공백이 아닌 2000자 이하여야 합니다.");
        }
    }

    public void delete(LocalDateTime now) {
        this.deletedAt = Objects.requireNonNull(now);
    }
}
