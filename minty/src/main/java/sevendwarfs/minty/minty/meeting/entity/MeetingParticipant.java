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
 * 회의 하나에 초대된 회원(출석부 한 줄)입니다. 호스트도 참여자 행을 가집니다.
 */
@Entity
@Table(name = "meeting_participants")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingParticipant extends BaseTimeEntity {

    @Id
    // 저장 어노테이션 (방법 = DB의 자동 번호 기능)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id", nullable = false)
    private Meeting meeting;

    // TODO(#42): 회원(member_id) 연관관계 추가
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParticipantRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InviteStatus inviteStatus;

    private LocalDateTime joinedAt;

    @Builder
    public MeetingParticipant(Meeting meeting, ParticipantRole role) {
        this.meeting = meeting;
        this.role = role;
        if (role == ParticipantRole.HOST) {
            this.inviteStatus = InviteStatus.ACCEPTED;  // 호스트는 처음부터 수락 상태
        } else {
            this.inviteStatus = InviteStatus.PENDING;   // 초대받은 사람은 대기 상태
        }
    }
}
