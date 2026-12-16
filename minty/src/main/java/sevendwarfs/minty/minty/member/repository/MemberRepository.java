package sevendwarfs.minty.minty.member.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

/**
 * 회원, 프로필 및 소속 데이터를 저장하고 조회합니다.
 */
@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByProviderAndProviderId(AuthProvider provider, String providerId);

    boolean existsByIdAndStatusAndWithdrawnAtIsNull(Long id, MemberStatus status);

    @Query("""
        select member
        from Member member
        left join fetch member.department
        where member.status = :status
          and member.withdrawnAt is null
          and member.id <> :memberId
          and (
              :keyword = ''
              or lower(coalesce(member.name, '')) like lower(concat('%', :keyword, '%'))
              or lower(coalesce(member.email, '')) like lower(concat('%', :keyword, '%'))
          )
        order by member.name asc, member.id asc
        """)
    List<Member> findInvitees(@Param("memberId") Long memberId, @Param("status") MemberStatus status,
                              @Param("keyword") String keyword);
}
