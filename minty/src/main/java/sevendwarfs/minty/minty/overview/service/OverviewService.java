package sevendwarfs.minty.minty.overview.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
//import sevendwarfs.minty.minty.common.exception.BusinessException;
//import sevendwarfs.minty.minty.common.exception.CommonErrorCode;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.overview.dto.DashboardCardResponse;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;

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
