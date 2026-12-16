package sevendwarfs.minty.minty.overview.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
//import sevendwarfs.minty.minty.common.exception.BusinessException;
//import sevendwarfs.minty.minty.common.exception.CommonErrorCode;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.member.entity.Department;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.overview.dto.DashboardCardResponse;
import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;
import sevendwarfs.minty.minty.overview.dto.PageResponse;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 회의, 송출, 녹음과 회의록 도메인의 조회 결과를 모읍니다.
 */
@Service
@RequiredArgsConstructor
public class OverviewService {

private final MemberRepository memberRepository;
private final MeetingParticipantRepository meetingParticipantRepository;
private final MinutesRepository minutesRepository;
private final Long TEMP_MEMBER_ID= 1L;


    public PageResponse<MeetingOverviewResponse> findMeetings(Long memberId, Pageable pageable) {

        Long organizationId = memberRepository.findById(memberId)
            .map(Member::getOrganization)
            .map(Organization::getId)
            .orElse(null);
        if (organizationId == null) {
            return toPageResponse(List.of(), pageable);
        }

        List<Meeting> meetings = meetingParticipantRepository.findAll().stream()
            .filter(p -> isInOrganization(p.getMember(), organizationId))
            .map(MeetingParticipant::getMeeting)
            .distinct()
            .filter(mee -> mee.getStatus() != MeetingStatus.CANCELED)
            .sorted(Comparator.comparing(Meeting::getStartAt))
            .toList();

        return  toPageResponse(meetings, pageable);
    }

    public PageResponse<MeetingOverviewResponse> findMyMeetings(Long id,Pageable pageable) {
        List<Meeting> meeting = meetingParticipantRepository.findAll()
            .stream()
            .filter(p-> p.getMember().getId().equals(id))
            .filter(p-> p.getInviteStatus() == InviteStatus.ACCEPTED)
            .map(MeetingParticipant::getMeeting)
            .filter(p-> p.getStatus() != MeetingStatus.CANCELED)
            .toList();

        return toPageResponse(meeting, pageable);
    }

    // TODO(#66): 공통 예외(BusinessException)가 생기면 회원이 없거나 부서가 없을 때 예외로 바꿉니다.
    public PageResponse<MeetingOverviewResponse> findDepartmentMeetings(Long id, Pageable pageable) {
        Long myDepartmentId = memberRepository.findById(id)
            .map(Member::getDepartment)
            .map(Department::getId)
            .orElse(null);
        if (myDepartmentId == null) {
            return toPageResponse(List.of(), pageable);
        }

        List<Meeting> meetings = meetingParticipantRepository.findAll().stream()
            .filter(p -> isInDepartment(p.getMember(), myDepartmentId))
            .map(MeetingParticipant::getMeeting)
            .filter(m -> m.getStatus() != MeetingStatus.CANCELED)
            .distinct()
            .sorted(Comparator.comparing(Meeting::getStartAt))
            .toList();
        return toPageResponse(meetings, pageable );
    }


    private PageResponse<MeetingOverviewResponse> toPageResponse(List<Meeting> meetings, Pageable pageable){
        int start = (int) Math.min(pageable.getOffset(), meetings.size());
        int end = Math.min(start + pageable.getPageSize(), meetings.size());

        List <MeetingOverviewResponse> content = meetings.subList(start, end).stream()
            .map(meeting -> MeetingOverviewResponse.from(meeting, findMinuteStatus(meeting.getId())))
            .toList();

        return PageResponse.from(new PageImpl<>(content, pageable, meetings.size()));

    }

    private boolean isInOrganization(Member member, Long organizationId) {
        return member.getOrganization() != null
            && member.getOrganization().getId().equals(organizationId);
    }

    private boolean isInDepartment(Member member, Long departmentId) {
        return member.getDepartment() != null
            && member.getDepartment().getId().equals(departmentId);
    }

    private MinutesStatus findMinuteStatus(Long meetingId){

        return minutesRepository.findByMeetingId(meetingId)
            .map(Minutes::getStatus)
            .orElse(null);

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
