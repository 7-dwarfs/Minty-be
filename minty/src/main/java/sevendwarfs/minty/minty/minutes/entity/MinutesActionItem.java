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
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

@Entity
@Table(name = "minutes_action_items", indexes = {
        @Index(name = "idx_minutes_action_items_order", columnList = "minutes_id, sort_order")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MinutesActionItem extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "minutes_id", nullable = false)
    private Minutes minutes;

    @Column(nullable = false, length = 500)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private MeetingParticipant assignee;

    @Column(length = 50)
    private String assigneeName;

    @Column
    private LocalDate dueDate;

    @Column(nullable = false)
    private Integer sortOrder;

    public static MinutesActionItem create(Minutes minutes, String content, MeetingParticipant assignee,
            String assigneeName, LocalDate dueDate, Integer sortOrder) {
        MinutesActionItem entity = new MinutesActionItem();
        entity.minutes = minutes;
        entity.content = content;
        entity.assignee = assignee;
        entity.assigneeName = assigneeName;
        entity.dueDate = dueDate;
        entity.sortOrder = sortOrder;
        return entity;
    }
}

