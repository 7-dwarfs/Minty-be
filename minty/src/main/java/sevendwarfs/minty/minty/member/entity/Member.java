package sevendwarfs.minty.minty.member.entity;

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

/**
 * 회원입니다. members 테이블. 사람의 첫 번째 겹이고, 회의에서는 MeetingParticipant(참여자)로 나타납니다.
 * - 소셜 로그인(provider + providerId)으로 가입하며 둘을 합친 값이 하나뿐입니다.
 * - 이름·이메일은 로그인 후에도 비어 있을 수 있으며, 프로필 수정에서 채웁니다.
 * - 전화번호·소속을 저장하면 profileCompleted가 true가 됩니다.
 * - 프로필 사진은 파일이 아니라 OAuth 제공자가 준 사진 주소만 저장합니다.
 * - 탈퇴하면 개인정보와 소속을 유지한 채 status를 WITHDRAWN으로 바꾸고 탈퇴 시각을 기록합니다.
 */
@Entity
@Table(name = "members", uniqueConstraints = {
        @UniqueConstraint(name = "uk_members_provider", columnNames = {"provider", "provider_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuthProvider provider;

    @Column(nullable = false, length = 100)
    private String providerId;

    @Column(length = 50)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(length = 50)
    private String nickname;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(length = 50)
    private String jobTitle;

    @Column(length = 500)
    private String profileImageUrl;

    @Column(nullable = false)
    private boolean profileCompleted;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberStatus status;

    private LocalDateTime withdrawnAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 소셜 로그인으로 처음 가입할 때 만든다. 프로필 항목은 프로필 저장 때 채운다.
    @Builder
    private Member(AuthProvider provider, String providerId, String name, String email, String profileImageUrl) {
        this.provider = provider;
        this.providerId = providerId;
        this.name = name;
        this.email = email;
        this.profileImageUrl = profileImageUrl;
        this.profileCompleted = false;
        this.status = MemberStatus.ACTIVE;
    }

    public void reactivate(String name, String email, String profileImageUrl) {
        if (this.status != MemberStatus.WITHDRAWN) {
            throw new IllegalStateException("탈퇴한 회원만 재가입할 수 있습니다.");
        }
        this.name = name;
        this.email = email;
        this.profileImageUrl = profileImageUrl;
        this.status = MemberStatus.ACTIVE;
        this.withdrawnAt = null;
    }

    public void updateProfile(String name, String email, String phone, Organization organization,
                              Department department, String jobTitle, String nickname) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        if (this.organization == null) {
            this.organization = organization;
        }
        this.department = department;
        this.jobTitle = jobTitle;
        this.nickname = nickname;
        this.profileCompleted = phone != null && !phone.isBlank()
            && this.organization != null;
    }

    public void updateProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    public void withdraw(LocalDateTime withdrawnAt) {
        if (this.status != MemberStatus.ACTIVE || this.withdrawnAt != null) {
            throw new IllegalStateException("활성 회원만 탈퇴할 수 있습니다.");
        }
        this.status = MemberStatus.WITHDRAWN;
        this.withdrawnAt = withdrawnAt;
        this.profileCompleted = false;
    }

}
