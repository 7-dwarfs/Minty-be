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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

/**
 * 회의록 수정 기록입니다. minutes_revisions 테이블. 만든 뒤에는 바꾸지 않는 스냅숏입니다.
 * - revisionNo는 회의록 안에서 1부터 붙는 기록 번호입니다.
 * - content는 그 시점의 문서 전체(TipTap JSON)입니다.
 * - editor는 저장한 참여자이며 AI 생성 기록만 비어 있습니다.
 * - 되돌리기(RESTORE)는 restoredFromRevisionNo에 원래 기록 번호를 남깁니다.
 */
@Entity
@Table(name = "minutes_revisions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_minutes_revisions_no", columnNames = {"minutes_id", "revision_no"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MinutesRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "minutes_id", nullable = false)
    private Minutes minutes;

    @Column(nullable = false)
    private Integer revisionNo;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "editor_id")
    private MeetingParticipant editor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RevisionChangeType changeType;

    private Integer restoredFromRevisionNo;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private MinutesRevision(Minutes minutes, Integer revisionNo, String content, MeetingParticipant editor,
            RevisionChangeType changeType, Integer restoredFromRevisionNo) {
        this.minutes = minutes;
        this.revisionNo = revisionNo;
        this.content = content;
        this.editor = editor;
        this.changeType = changeType;
        this.restoredFromRevisionNo = restoredFromRevisionNo;
    }
}
