package sevendwarfs.minty.minty.meeting.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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
import sevendwarfs.minty.minty.member.entity.Member;

/**
 * 회의 예약입니다. meetings 테이블. 모든 회의는 참여자가 한 장소에 모이는 현장 회의입니다.
 * - 장소는 사내 회의실(meetingRoom)과 외부 장소(location) 중 하나만 씁니다.
 *   locationDetail(상세 안내)은 외부 장소일 때만 씁니다. (DB CHECK 제약)
 * - maxParticipants는 호스트를 포함하고, 초대 대기·수락 인원을 셉니다.
 * - eventColor는 캘린더 일정 색이며 예약할 때 GRAY입니다.
 * - endAt은 startAt보다 뒤여야 합니다. (DB CHECK 제약)
 */
@Entity
@Table(name = "meetings", indexes = {
        @Index(name = "idx_meetings_room_start", columnList = "meeting_room_id, start_at"),
        @Index(name = "idx_meetings_host_start", columnList = "host_id, start_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id", nullable = false)
    private Member host;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_room_id")
    private MeetingRoom meetingRoom;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 255)
    private String location;

    @Column(length = 255)
    private String locationDetail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EventColor eventColor;

    @Column(nullable = false)
    private Integer maxParticipants;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Column(columnDefinition = "TEXT")
    private String agenda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeetingStatus status;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 예약할 때 만든다. 일정 색은 GRAY, 상태는 SCHEDULED로 시작한다.
    @Builder
    private Meeting(Member host, MeetingRoom meetingRoom, String title, String location, String locationDetail,
            Integer maxParticipants, LocalDateTime startAt, LocalDateTime endAt, String agenda) {
        this.host = host;
        this.meetingRoom = meetingRoom;
        this.title = title;
        this.location = location;
        this.locationDetail = locationDetail;
        this.eventColor = EventColor.GRAY;
        this.maxParticipants = maxParticipants;
        this.startAt = startAt;
        this.endAt = endAt;
        this.agenda = agenda;
        this.status = MeetingStatus.SCHEDULED;
    }
}
