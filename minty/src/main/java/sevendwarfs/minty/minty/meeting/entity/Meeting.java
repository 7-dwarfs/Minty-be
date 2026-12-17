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

    // 주최자가 처음 입장해 방송을 시작한 시각. 시작 전에는 null
    private LocalDateTime broadcastStartedAt;

    // 방송이 끝난 시각. 끝나기 전에는 null
    private LocalDateTime broadcastEndedAt;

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

    // 내부 회의인지 확인한다 (회의실이 있으면 내부 회의)
    public boolean isInternal() {
        return meetingRoom != null;
    }

    // 회의 정보를 고친다. null로 온 값은 바꾸지 않는다.
    public void update(String title, LocalDateTime startAt, LocalDateTime endAt, Integer maxParticipants,
            String agenda, EventColor eventColor) {
        if (title != null) {
            this.title = title;
        }
        // 회의 시작 시각
        if (startAt != null) {
            this.startAt = startAt;
            // 아직 시작하지 않은 진행 중 회의의 시각을 옮기면 예정으로 되돌린다. 새 시각이 되면 다시 진행 중이 된다.
            if (this.status == MeetingStatus.IN_PROGRESS && this.broadcastStartedAt == null) {
                this.status = MeetingStatus.SCHEDULED;
            }
        }
        // 회의 종료 시각
        if (endAt != null) {
            this.endAt = endAt;
        }
        if (maxParticipants != null) {
            this.maxParticipants = maxParticipants;
        }
        // 회의 안건과 메모
        if (agenda != null) {
            this.agenda = agenda;
        }
        if (eventColor != null) {
            this.eventColor = eventColor;
        }
    }

    // 장소를 사내 회의실로 바꾼다 (내부 회의가 된다)
    public void changeToRoom(MeetingRoom meetingRoom) {
        this.meetingRoom = meetingRoom;
        this.location = null;
        this.locationDetail = null;
    }

    // 장소를 외부 장소로 바꾼다 (외부 회의가 된다)
    public void changeToLocation(String location, String locationDetail) {
        this.meetingRoom = null;
        this.location = location;
        this.locationDetail = locationDetail;
    }

    // 외부 장소는 그대로 두고 상세 안내만 바꾼다 (null이면 상세 안내를 비운다)
    public void changeLocationDetail(String locationDetail) {
        this.locationDetail = locationDetail;
    }

    // 회의를 취소한다
    public void cancel() {
        this.status = MeetingStatus.CANCELED;
    }
}
