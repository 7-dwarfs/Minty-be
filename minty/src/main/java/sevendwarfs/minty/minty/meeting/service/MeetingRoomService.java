package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.dto.MeetingRoomResponseDTO;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.repository.MeetingRoomRepository;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingRoomService {

    private final MeetingRoomRepository meetingRoomRepository;
    private final MemberRepository memberRepository;

    // 로그인 회원 소속의 회의실 목록을 조회한다.
    // 시간을 함께 보내면 그 시간에 예약할 수 있는지(available)를 채운다.
    public List<MeetingRoomResponseDTO> findMeetingRooms(Long memberId, LocalDateTime startAt,
                                                         LocalDateTime endAt) {
        boolean hasTime = checkTime(startAt, endAt);

        Member member = memberRepository.findById(memberId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));
        // 소속이 없으면 예약할 수 있는 회의실도 없다
        Organization organization = member.getOrganization();
        if (organization == null) {
            return List.of();
        }

        Long organizationId = organization.getId();
        if (!hasTime) {
            return meetingRoomRepository.findByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(meetingRoom -> MeetingRoomResponseDTO.of(meetingRoom, null))
                .toList();
        }

        Set<Long> bookedRoomIds = meetingRoomRepository.findBookedRoomIds(organizationId, startAt, endAt);
        return meetingRoomRepository.findByOrganizationIdOrderByNameAsc(organizationId).stream()
            .map(meetingRoom -> MeetingRoomResponseDTO.of(meetingRoom,
                !bookedRoomIds.contains(meetingRoom.getId())))
            .toList();
    }

    // 시간은 둘 다 보내거나 둘 다 보내지 않는다. 둘 다 보냈는지 돌려준다.
    private boolean checkTime(LocalDateTime startAt, LocalDateTime endAt) {
        if (startAt == null && endAt == null) {
            return false;
        }
        if (startAt == null || endAt == null) {
            throw requestError(MeetingErrorCode.MEETING_ROOM_TIME_REQUIRED);
        }
        if (!endAt.isAfter(startAt)) {
            throw requestError(MeetingErrorCode.MEETING_INVALID_TIME);
        }
        return true;
    }

    private ResponseStatusException requestError(MeetingErrorCode error) {
        return new ResponseStatusException(error.getStatus(), error.getMessage());
    }
}
