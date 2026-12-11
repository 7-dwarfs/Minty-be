package sevendwarfs.minty.minty.meeting.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import sevendwarfs.minty.minty.member.entity.Organization;

/**
 * 사내 회의실입니다. meeting_rooms 테이블. 장소의 두 번째 겹(소속 → 회의실)입니다.
 * 내부 회의를 예약할 때 고르며, 이름은 소속 안에서 하나뿐입니다.
 * capacity(최대 인원)는 그 회의실 회의의 최대 참여 인원 상한입니다.
 */
@Entity
@Table(name = "meeting_rooms", uniqueConstraints = {
        @UniqueConstraint(name = "uk_meeting_rooms_name", columnNames = {"organization_id", "name"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private Integer capacity;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private MeetingRoom(Organization organization, String name, Integer capacity) {
        this.organization = organization;
        this.name = name;
        this.capacity = capacity;
    }
}
