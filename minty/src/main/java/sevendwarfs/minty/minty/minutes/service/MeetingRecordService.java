package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.MeetingDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ParticipantDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ParticipantNameDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.SegmentDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.TranscriptDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ViewerDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordQueryRepository;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.MeetingRow;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.ParticipantRow;
import sevendwarfs.minty.minty.minutes.repository.MeetingRecordRows.TranscriptRow;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingRecordService {

    static final String TRANSCRIPT_PROCESSING = "PROCESSING";
    static final String TRANSCRIPT_FAILED = "FAILED";
    static final String TRANSCRIPT_DONE = "DONE";

    private static final String WITHDRAWN_NAME = "탈퇴한 회원";
    private static final String UNKNOWN_NAME = "이름 없음";

    private final MinutesAccessService minutesAccessService;
    private final MeetingRecordQueryRepository meetingRecordQueryRepository;
    private final MinutesRepository minutesRepository;
    private final ObjectMapper objectMapper;

    public MeetingRecordResponseDTO findMeetingRecord(Long meetingId, Long loginMemberId) {
        AccessibleMeeting accessibleMeeting = minutesAccessService.findAccessibleMeeting(meetingId, loginMemberId);
        List<ParticipantRow> participants = accessibleMeeting.participants();
        Map<Long, ParticipantRow> participantsById = participants.stream()
                .collect(Collectors.toMap(ParticipantRow::id, Function.identity()));
        MinutesDTO minutes = findMinutes(meetingId, participantsById);
        ParticipantRow viewer = accessibleMeeting.loginParticipant();
        boolean canEdit = MinutesAccessService.canRead(viewer)
                && !MinutesAccessService.WITHDRAWN.equals(viewer.memberStatus())
                && minutes.getStatus() == MinutesStatus.COMPLETED;

        return new MeetingRecordResponseDTO(
                toMeetingDTO(accessibleMeeting.meeting(), participants),
                findTranscript(meetingId),
                minutes,
                new ViewerDTO(viewer.id(), displayName(viewer), canEdit));
    }

    private MeetingDTO toMeetingDTO(MeetingRow meeting, List<ParticipantRow> participants) {
        ParticipantNameDTO host = participants.stream()
                .filter(p -> MinutesAccessService.HOST.equals(p.role()))
                .findFirst()
                .map(this::toParticipantNameDTO)
                .orElse(null);
        List<ParticipantDTO> participantDTOs = participants.stream()
                .filter(MinutesAccessService::canRead)
                .map(p -> new ParticipantDTO(p.id(), displayName(p), p.role(), p.joinedAt()))
                .toList();
        return new MeetingDTO(meeting.id(), meeting.title(), meeting.status(), meeting.startAt(),
                meeting.endAt(), meeting.roomName(), meeting.location(), meeting.agenda(), host, participantDTOs);
    }

    private TranscriptDTO findTranscript(Long meetingId) {
        List<TranscriptRow> transcripts = meetingRecordQueryRepository.findTranscripts(meetingId);
        String status = aggregateStatus(transcripts);
        if (!TRANSCRIPT_DONE.equals(status)) {
            return new TranscriptDTO(status, null);
        }
        List<SegmentDTO> segments = meetingRecordQueryRepository.findSegments(
                        transcripts.stream().map(TranscriptRow::id).toList()).stream()
                .map(s -> new SegmentDTO(s.id(), s.recordingId(), s.startMs(), s.endMs(), s.content()))
                .toList();
        return new TranscriptDTO(status, segments);
    }

    private String aggregateStatus(List<TranscriptRow> transcripts) {
        if (transcripts.isEmpty()) {
            return null;
        }
        if (transcripts.stream().anyMatch(t -> TRANSCRIPT_PROCESSING.equals(t.status()))) {
            return TRANSCRIPT_PROCESSING;
        }
        if (transcripts.stream().anyMatch(t -> TRANSCRIPT_FAILED.equals(t.status()))) {
            return TRANSCRIPT_FAILED;
        }
        return TRANSCRIPT_DONE;
    }

    private MinutesDTO findMinutes(Long meetingId, Map<Long, ParticipantRow> participantsById) {
        Minutes minutes = minutesRepository.findByMeetingId(meetingId).orElse(null);
        if (minutes == null || minutes.getStatus() != MinutesStatus.COMPLETED) {
            return new MinutesDTO(minutes == null ? null : minutes.getStatus(), null, null, null, null);
        }
        ParticipantRow editor = minutes.getLastEditor() == null
                ? null : participantsById.get(minutes.getLastEditor().getId());
        JsonNode content = minutes.getContent() == null ? null : objectMapper.readTree(minutes.getContent());
        return new MinutesDTO(minutes.getStatus(), content, minutes.getVersion(),
                editor == null ? null : toParticipantNameDTO(editor), minutes.getUpdatedAt());
    }

    private ParticipantNameDTO toParticipantNameDTO(ParticipantRow participant) {
        return new ParticipantNameDTO(participant.id(), displayName(participant));
    }

    private String displayName(ParticipantRow participant) {
        if (MinutesAccessService.WITHDRAWN.equals(participant.memberStatus())) {
            return WITHDRAWN_NAME;
        }
        if (participant.memberName() != null && !participant.memberName().isBlank()) {
            return participant.memberName();
        }
        if (participant.memberNickname() != null && !participant.memberNickname().isBlank()) {
            return participant.memberNickname();
        }
        return UNKNOWN_NAME;
    }
}
