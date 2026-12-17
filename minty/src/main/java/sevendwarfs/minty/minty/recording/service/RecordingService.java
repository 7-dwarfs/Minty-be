package sevendwarfs.minty.minty.recording.service;

import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.recording.dto.RecordingStartResponseDTO;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.repository.RecordingMeetingAccessRepository;
import sevendwarfs.minty.minty.recording.repository.RecordingRepository;

/**
 * 녹음 저장과 전사를 처리합니다.
 * 녹음 시작(녹음 행과 입장권 만들기)과 녹음 종료 시각 기록을 맡습니다. 조각을 받는 일은 RecordingStreamService가 합니다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RecordingService {

    private final RecordingRepository recordingRepository;
    private final RecordingMeetingAccessRepository meetingAccessRepository;
    private final RecordingTicketStore ticketStore;
    private final RecordingFileStorage fileStorage;

    /*
     * 주최자만, 끝나거나 취소되지 않은 회의에서만 시작할 수 있다.
     * 회의를 IN_PROGRESS로 바꾸는 API가 아직 없어 송출 입장과 같은 기준(ENDED·CANCELED만 거절)을 쓴다.
     * 연결이 끊겼다 다시 시작하면 이 메서드를 다시 불러 새 녹음을 만든다(회의 하나에 녹음 여러 개).
     */
    @Transactional
    public RecordingStartResponseDTO startRecording(Long meetingId, Long memberId) {
        endExpiredTickets();

        Meeting meeting = meetingAccessRepository.findMeetingWithHost(meetingId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."));

        if (!meeting.getHost().getId().equals(memberId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "회의 주최자만 녹음할 수 있습니다.");
        }

        if (meeting.getStatus() == MeetingStatus.ENDED || meeting.getStatus() == MeetingStatus.CANCELED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "끝나거나 취소된 회의는 녹음할 수 없습니다.");
        }

        Recording recording = recordingRepository.save(Recording.builder()
            .meeting(meeting)
            .filePath(fileStorage.newFilePath(meetingId))
            .build());

        RecordingTicket ticket = ticketStore.issue(recording.getId(), meetingId, memberId, recording.getFilePath());
        log.info("Recording created. meetingId={}, recordingId={}", meetingId, recording.getId());

        return new RecordingStartResponseDTO(recording.getId(), ticket.value(),
            RecordingTicketStore.TICKET_TTL.toSeconds());
    }

    // ended_at이 채워진 녹음이 STT 변환 대상이 된다(#47). 이미 끝난 녹음은 바꾸지 않는다.
    @Transactional
    public void markEnded(Long recordingId) {
        recordingRepository.markEndedIfOpen(recordingId, LocalDateTime.now());
    }

    // 입장권을 받고 30초 안에 START를 보내지 않은 녹음은 받을 길이 없으므로 끝난 녹음으로 표시한다.
    @Transactional
    public void endExpiredTickets() {
        List<RecordingTicket> expired = ticketStore.removeExpired();
        for (RecordingTicket ticket : expired) {
            markEnded(ticket.recordingId());
        }
    }

    // 서버가 꺼질 때 받고 있던 녹음은 이어 받을 수 없다. 켜질 때 ended_at이 빈 녹음을 모두 닫는다.
    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.HIGHEST_PRECEDENCE)
    @Transactional
    public void endUnfinishedRecordings() {
        int ended = recordingRepository.markAllOpenEnded(LocalDateTime.now());
        if (ended > 0) {
            log.info("Closed recordings left open before restart. count={}", ended);
        }
    }
}
