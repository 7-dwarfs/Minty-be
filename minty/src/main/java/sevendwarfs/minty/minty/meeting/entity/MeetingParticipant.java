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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;
import sevendwarfs.minty.minty.member.entity.Member;

@Entity
@Table(name = "meeting_participants", uniqueConstraints = {
        @UniqueConstraint(name = "uk_meeting_participants", columnNames = {"meeting_id", "member_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingParticipant extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id", nullable = false)
    private Meeting meeting;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParticipantRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InviteStatus inviteStatus;

    @Column
    private LocalDateTime joinedAt;

    public static MeetingParticipant create(Meeting meeting, Member member, ParticipantRole role,
            InviteStatus inviteStatus, LocalDateTime joinedAt) {
        MeetingParticipant entity = new MeetingParticipant();
        entity.meeting = meeting;
        entity.member = member;
        entity.role = role;
        entity.inviteStatus = inviteStatus;
        entity.joinedAt = joinedAt;
        return entity;
    }
}

