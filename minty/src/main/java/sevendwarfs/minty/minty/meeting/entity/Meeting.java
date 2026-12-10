package sevendwarfs.minty.minty.meeting.entity;

import jakarta.persistence.CheckConstraint;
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
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;
import sevendwarfs.minty.minty.member.entity.Member;

/**
 * 회의, 회의실과 참석자 영속 모델을 정의합니다.
 */
@Entity
@Table(name = "meetings", indexes = {
        @Index(name = "idx_meetings_room_start", columnList = "meeting_room_id, start_at"),
        @Index(name = "idx_meetings_host_start", columnList = "host_id, start_at")
}, check = {
        @CheckConstraint(name = "ck_meetings_place",
                constraint = "(meeting_room_id IS NULL) <> (location IS NULL)"
                        + " AND (location IS NULL OR CHAR_LENGTH(TRIM(location)) > 0)"),
        @CheckConstraint(name = "ck_meetings_max_participants", constraint = "max_participants > 0"),
        @CheckConstraint(name = "ck_meetings_time", constraint = "end_at > start_at")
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

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 255)
    private String location;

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

    public static Meeting create(Member host, MeetingRoom meetingRoom, String title, String location,
            Integer maxParticipants, LocalDateTime startAt, LocalDateTime endAt, String agenda,
            MeetingStatus status) {
        if ((meetingRoom == null) == (location == null) || (location != null && location.isBlank())) {
            throw new IllegalArgumentException("사내 회의실과 외부 장소 중 하나만 필요합니다.");
        }
        if (maxParticipants == null || maxParticipants < 1) {
            throw new IllegalArgumentException("최대 참여 인원은 1명 이상이어야 합니다.");
        }
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw new IllegalArgumentException("종료 시각은 시작 시각보다 뒤여야 합니다.");
        }
        Meeting entity = new Meeting();
        entity.host = host;
        entity.meetingRoom = meetingRoom;
        entity.title = title;
        entity.location = location;
        entity.maxParticipants = maxParticipants;
        entity.startAt = startAt;
        entity.endAt = endAt;
        entity.agenda = agenda;
        entity.status = status;
        return entity;
    }
}
