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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;

@Entity
@Table(name = "minutes_decisions", indexes = {
        @Index(name = "idx_minutes_decisions_order", columnList = "minutes_id, sort_order")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MinutesDecision extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "minutes_id", nullable = false)
    private Minutes minutes;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(nullable = false)
    private Integer sortOrder;

    public static MinutesDecision create(Minutes minutes, String content, Integer sortOrder) {
        MinutesDecision entity = new MinutesDecision();
        entity.minutes = minutes;
        entity.content = content;
        entity.sortOrder = sortOrder;
        return entity;
    }
}

