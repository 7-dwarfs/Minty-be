package sevendwarfs.minty.minty.minutes.entity;

import jakarta.persistence.CheckConstraint;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

@Entity
@Table(name = "minutes_revisions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_minutes_revisions_no", columnNames = {"minutes_id", "revision_no"})
}, check = {
        @CheckConstraint(name = "ck_minutes_revisions_editor",
                constraint = "(change_type = 'AI_GENERATED') = (editor_id IS NULL)"),
        @CheckConstraint(name = "ck_minutes_revisions_restore",
                constraint = "(change_type = 'RESTORE') = (restored_from_revision_no IS NOT NULL)")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MinutesRevision extends BaseTimeEntity {

    private static final int INITIAL_REVISION_NO = 1;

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

    @Column
    private Integer restoredFromRevisionNo;

    public static MinutesRevision aiGenerated(Minutes minutes, String content) {
        return create(minutes, INITIAL_REVISION_NO, content, null, RevisionChangeType.AI_GENERATED, null);
    }

    public static MinutesRevision edit(Minutes minutes, Integer revisionNo, String content,
            MeetingParticipant editor) {
        return create(minutes, revisionNo, content, editor, RevisionChangeType.EDIT, null);
    }

    public static MinutesRevision restore(Minutes minutes, Integer revisionNo, String content,
            MeetingParticipant editor, Integer fromNo) {
        return create(minutes, revisionNo, content, editor, RevisionChangeType.RESTORE, fromNo);
    }

    private static MinutesRevision create(Minutes minutes, Integer revisionNo, String content,
            MeetingParticipant editor, RevisionChangeType changeType, Integer restoredFromRevisionNo) {
        if (minutes == null || revisionNo == null || revisionNo < INITIAL_REVISION_NO
                || content == null || content.isBlank()) {
            throw new IllegalArgumentException("회의록과 기록 번호와 문서가 필요합니다.");
        }
        if ((changeType == RevisionChangeType.AI_GENERATED) != (editor == null)) {
            throw new IllegalArgumentException("사용자가 만든 기록에는 수정자가 필요합니다.");
        }
        if ((changeType == RevisionChangeType.RESTORE) != (restoredFromRevisionNo != null)
                || (restoredFromRevisionNo != null && restoredFromRevisionNo < INITIAL_REVISION_NO)) {
            throw new IllegalArgumentException("되돌리기 기록에는 원래 기록 번호가 필요합니다.");
        }
        MinutesRevision revision = new MinutesRevision();
        revision.minutes = minutes;
        revision.revisionNo = revisionNo;
        revision.content = content;
        revision.editor = editor;
        revision.changeType = changeType;
        revision.restoredFromRevisionNo = restoredFromRevisionNo;
        return revision;
    }
}
