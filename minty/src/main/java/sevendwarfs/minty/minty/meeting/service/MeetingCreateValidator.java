package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;

/**
 * 회의 생성 요청의 시간, 참여 인원, 회의실 소속을 검증합니다.
 */
@Component
public class MeetingCreateValidator {

    private static final int MAX_PARTICIPANTS = 10;

    public void validateMeetingTime(LocalDateTime startAt, LocalDateTime endAt) {
        if (startAt.isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "회의 시작 시각은 현재 시각보다 빠를 수 없습니다.");
        }
        if (endAt.isBefore(startAt)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "회의 종료 시각은 시작 시각보다 빠를 수 없습니다.");
        }
    }

    public void validateParticipantLimit(Integer maxParticipants, List<Long> participantIds) {
        if (maxParticipants > MAX_PARTICIPANTS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "최대 참여 인원은 " + MAX_PARTICIPANTS + "명을 넘을 수 없습니다.");
        }
        int participantCount = (participantIds == null ? 0 : participantIds.size()) + 1;
        if (participantCount > MAX_PARTICIPANTS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "호스트를 포함한 참여 인원은 " + MAX_PARTICIPANTS + "명을 넘을 수 없습니다.");
        }
    }

    public void validateMeetingRoomOrganization(Member host, MeetingRoom meetingRoom) {
        Organization hostOrganization = host.getOrganization();
        if (hostOrganization == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "회의실을 예약하려면 호스트의 소속이 필요합니다.");
        }
        Organization roomOrganization = meetingRoom.getOrganization();
        if (roomOrganization == null || !Objects.equals(hostOrganization.getId(), roomOrganization.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "호스트의 소속과 회의실의 소속이 다릅니다.");
        }
    }
}
