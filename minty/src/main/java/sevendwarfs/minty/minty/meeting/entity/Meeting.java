package sevendwarfs.minty.minty.meeting.entity;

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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;

/**
 * NoArgsConstructor : 매개변수가 없는 빈 생성자를 자동으로 만들어줌. _JPA가 조회할때 알아서 만듬
 * 참여자가 한 장소에 모이는 현장 회의입니다.
 * 내부 회의는 meetingRoom(사내 회의실)을, 외부 회의는 location(외부 장소)을 씁니다. 둘 중 하나만 넣습니다.
 */
@Entity
@Table(name = "meetings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // TODO(#42): 호스트 회원(host_id) 연관관계 추가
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
    private int maxParticipants;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Column(columnDefinition = "TEXT")
    private String agenda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeetingStatus status;

    @Builder
    public Meeting(
        MeetingRoom meetingRoom, String location,
        String locationDetail,
        String title, LocalDateTime startAt,
        LocalDateTime endAt, int maxParticipants,
        String agenda
    ) {
        this.meetingRoom = meetingRoom;
        this.location = location;
        this.locationDetail = locationDetail;
        this.title = title;
        this.startAt = startAt;
        this.endAt = endAt;
        this.maxParticipants = maxParticipants;
        this.agenda = agenda;
        this.eventColor = EventColor.GRAY;      // 예약하면 회색으로 시작한다
        this.status = MeetingStatus.SCHEDULED;  // 예약하면 예정 상태로 시작한다
    }

    // 내부 회의인지 확인한다 (회의실이 있으면 내부 회의)
    public boolean isInternal() {
        return meetingRoom != null;
    }

    // 회의 정보를 고친다. null로 온 값은 바꾸지 않는다.
    public void update(
        String title, LocalDateTime startAt,
        LocalDateTime endAt, Integer maxParticipants,
        String agenda, EventColor eventColor
    ) {
        if (title != null) {
            this.title = title;
        }
        // 회의 시작 시각
        if (startAt != null) {
            this.startAt = startAt;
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

    // 회의를 취소한다
    public void cancel() {
        this.status = MeetingStatus.CANCELED;
    }
}
