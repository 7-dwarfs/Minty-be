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
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import sevendwarfs.minty.minty.member.entity.Member;

/**
 * 회의 참여자입니다. meeting_participants 테이블. 사람의 두 번째 겹(회원 → 회의 참여자)입니다.
 * - 한 회원은 한 회의에 한 번만 참여자가 됩니다.
 * - 채팅 보낸 사람, 회의록 수정자·의견 작성자는 회원이 아니라 이 참여자를 가리킵니다.
 * - 호스트는 role이 HOST이고 inviteStatus가 ACCEPTED입니다.
 * - joinedAt은 처음 회의 화면을 연 시각이며, 열지 않았으면 비어 있습니다.
 * - 초대를 취소해도 행은 지우지 않고 inviteStatus를 CANCELED로 바꿉니다.
 */
@Entity
@Table(name = "meeting_participants", uniqueConstraints = {
        @UniqueConstraint(name = "uk_meeting_participants", columnNames = {"meeting_id", "member_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingParticipant {

    @Id
    // 저장 어노테이션 (방법 = DB의 자동 번호 기능)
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

    private LocalDateTime joinedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private MeetingParticipant(Meeting meeting, Member member, ParticipantRole role, InviteStatus inviteStatus) {
        this.meeting = meeting;
        this.member = member;
        this.role = role;
        this.inviteStatus = inviteStatus;
    }

    // 초대에 응답한다 (수락 또는 거절)
    public void respond(InviteStatus inviteStatus) {
        this.inviteStatus = inviteStatus;
    }
}
