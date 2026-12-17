package sevendwarfs.minty.minty.overview.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
//import sevendwarfs.minty.minty.common.exception.BusinessException;
//import sevendwarfs.minty.minty.common.exception.CommonErrorCode;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.member.entity.Department;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.overview.dto.DashboardCardResponse;
import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;
import sevendwarfs.minty.minty.overview.dto.OverviewSort;
import sevendwarfs.minty.minty.overview.dto.PageResponse;
import sevendwarfs.minty.minty.overview.repository.OverviewMeetingCondition;
import sevendwarfs.minty.minty.overview.repository.OverviewMeetingRepository;
import sevendwarfs.minty.minty.overview.repository.OverviewMeetingRow;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 회의, 송출, 녹음과 회의록 도메인의 조회 결과를 모읍니다.
 * - 세 탭 모두 취소된 회의를 빼고, 필터 → 정렬 → 페이지 순서로 DB에서 처리합니다.
 * - 내 역할은 로그인 회원이 개설한 회의면 HOST(초대 상태와 무관), 초대를 수락했으면 ATTENDEE, 나머지는 null입니다.
 * - 목록은 보여 주기만 하고 회의 열람 권한은 회의 기록 열람 API가 따로 정합니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OverviewService {

private final MemberRepository memberRepository;
    private final OverviewMeetingRepository overviewMeetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MinutesRepository minutesRepository;
private final Long TEMP_MEMBER_ID= 1L;


    // 같은 회사 회원이 참여자로 있는 회의 (로그인 회원이 거절했거나 초대받지 않은 회의도 보인다)
    public PageResponse<MeetingOverviewResponse> findMeetings(Long memberId, Pageable pageable, OverviewSort sort,
            boolean absentOnly, String keyword) {

        Long organizationId = memberRepository.findById(memberId)
            .map(Member::getOrganization)
            .map(Organization::getId)
            .orElse(null);
        if (organizationId == null) {
            return toPageResponse(memberId, Page.empty(pageable));
        }

        OverviewMeetingCondition condition =
                OverviewMeetingCondition.organization(organizationId, memberId, absentOnly, sort, keyword);
        return toPageResponse(memberId, overviewMeetingRepository.findAllOverviewRows(condition, pageable));
    }

    // 로그인 회원이 개설했거나 초대를 수락한 회의. 미참석 필터를 켜면 0건이다.
    public PageResponse<MeetingOverviewResponse> findMyMeetings(Long id, Pageable pageable, OverviewSort sort,
            boolean absentOnly, String keyword) {
        OverviewMeetingCondition condition = OverviewMeetingCondition.mine(id, absentOnly, sort, keyword);
        return toPageResponse(id, overviewMeetingRepository.findAllOverviewRows(condition, pageable));
    }

    // TODO(#66): 공통 예외(BusinessException)가 생기면 회원이 없거나 부서가 없을 때 예외로 바꿉니다.
    public PageResponse<MeetingOverviewResponse> findDepartmentMeetings(Long id, Pageable pageable,
            OverviewSort sort, boolean absentOnly, String keyword) {
        Long myDepartmentId = memberRepository.findById(id)
            .map(Member::getDepartment)
            .map(Department::getId)
            .orElse(null);
        if (myDepartmentId == null) {
            return toPageResponse(id, Page.empty(pageable));
        }

        OverviewMeetingCondition condition =
                OverviewMeetingCondition.department(myDepartmentId, id, absentOnly, sort, keyword);
        return toPageResponse(id, overviewMeetingRepository.findAllOverviewRows(condition, pageable));
    }


    private PageResponse<MeetingOverviewResponse> toPageResponse(Long memberId, Page<OverviewMeetingRow> rows) {
        return PageResponse.from(rows.map(row ->
                MeetingOverviewResponse.from(row.meeting(), row.minuteStatus(), row.minutesPublished(),
                        resolveMyRole(memberId, row), row.inMyDepartment(), row.hostName(),
                        row.attendeeNames())));
    }

    // 목록 쿼리의 내 역할 정렬·미참석 필터 식과 같은 규칙이다.
    private ParticipantRole resolveMyRole(Long memberId, OverviewMeetingRow row) {
        if (Objects.equals(row.hostId(), memberId)) {
            return ParticipantRole.HOST;
        }
        if (row.myInviteStatus() == InviteStatus.ACCEPTED) {
            return ParticipantRole.ATTENDEE;
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<DashboardCardResponse> findCardMeetings(long memberId) {
        Map<Meeting, List<MeetingParticipant>> participantsByMeeting = meetingParticipantRepository.findAll().stream()
            .filter(p -> p.getInviteStatus() == InviteStatus.ACCEPTED)
            .filter(p -> p.getMeeting().getStatus() != MeetingStatus.CANCELED)
            .collect(Collectors.groupingBy(MeetingParticipant::getMeeting));

        return participantsByMeeting.entrySet().stream()
            .filter(e -> e.getValue().stream().anyMatch(p -> p.getMember().getId().equals(memberId)))
            .map(e -> toCard(e.getKey(), e.getValue()))
            .sorted(Comparator.comparing(DashboardCardResponse::getStartAt))
            .toList();
    }

    private DashboardCardResponse toCard(Meeting meeting, List<MeetingParticipant> participants) {
        List<String> names = participants.stream()
            .map(p -> p.getMember().getName())
            .filter(Objects::nonNull)
            .toList();
        Minutes minutes = minutesRepository.findByMeetingId(meeting.getId()).orElse(null);
        return DashboardCardResponse.from(meeting,names,minutes);
    }

}
