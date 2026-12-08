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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;
import sevendwarfs.minty.minty.member.entity.Member;

@Entity
@Table(name = "meetings", uniqueConstraints = {
        @UniqueConstraint(name = "uk_meetings_room_code", columnNames = "room_code")
}, indexes = {
        @Index(name = "idx_meetings_room_start", columnList = "meeting_room_id, start_at"),
        @Index(name = "idx_meetings_host_start", columnList = "host_id, start_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id", nullable = false)
    private Member host;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_room_id")
    private MeetingRoom meetingRoom;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeetingType meetingType;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 50)
    private String roomCode;

    @Column(length = 255)
    private String location;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Column(columnDefinition = "TEXT")
    private String agenda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeetingStatus status;

    public static Meeting create(Member host, MeetingRoom meetingRoom, MeetingType meetingType, String title,
            String roomCode, String location, LocalDateTime startAt, LocalDateTime endAt, String agenda,
            MeetingStatus status) {
        Meeting entity = new Meeting();
        entity.host = host;
        entity.meetingRoom = meetingRoom;
        entity.meetingType = meetingType;
        entity.title = title;
        entity.roomCode = roomCode;
        entity.location = location;
        entity.startAt = startAt;
        entity.endAt = endAt;
        entity.agenda = agenda;
        entity.status = status;
        return entity;
    }
}

