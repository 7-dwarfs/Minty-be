package sevendwarfs.minty.minty.member.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.member.dto.InviteeResponse;
import sevendwarfs.minty.minty.member.dto.MemberResponse;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

/**
 * 회원 등록, 프로필 관리, 소속 조회와 초대 대상 검색을 처리합니다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;

    public MemberResponse findMe(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(member -> member.getStatus() == MemberStatus.ACTIVE && member.getWithdrawnAt() == null)
            .map(MemberResponse::from)
            .orElseThrow(() -> new UsernameNotFoundException("활성 회원을 찾을 수 없습니다."));
    }

    public List<InviteeResponse> findInvitees(Long memberId, String keyword) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim();

        return memberRepository.findInvitees(memberId, MemberStatus.ACTIVE, normalizedKeyword).stream()
            .map(InviteeResponse::from)
            .toList();
    }
}
