package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarResponseDTO;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;

/**
 * 회의 예약과 참석 권한, 상태 변경 등 핵심 회의 운영을 처리합니다.
 */
@Service
@RequiredArgsConstructor
public class MeetingService {

    // TODO(#41): 로그인 연결 전까지 DB에 미리 넣은 더미 회원을 요청한 회원으로 쓴다
    private static final Long TEMP_MEMBER_ID = 1L;

    private final MeetingParticipantRepository meetingParticipantRepository;

    // 캘린더에 보여 줄 내 회의(주최·참석)를 기간으로 찾는다. 취소된 회의는 뺀다.
    @Transactional(readOnly = true)
    public List<MeetingCalendarResponseDTO> getCalendar(MeetingCalendarRequestDTO request) {
        // to 날짜의 회의까지 포함하도록 끝은 다음 날 0시로 잡는다
        LocalDateTime start = request.getFrom().atStartOfDay();
        LocalDateTime end = request.getTo().plusDays(1).atStartOfDay();

        return meetingParticipantRepository
            .findCalendar(TEMP_MEMBER_ID, MeetingStatus.CANCELED, start, end)
            .stream()
            .map(MeetingCalendarResponseDTO::from)
            .toList();
    }
}
