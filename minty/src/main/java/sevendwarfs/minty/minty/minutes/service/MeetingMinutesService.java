package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MeetingDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ParticipantDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ParticipantNameDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.SegmentDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.TranscriptDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ViewerDTO;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesSegmentRepository;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesTranscriptRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingMinutesService {

    private static final String WITHDRAWN_NAME = "탈퇴한 회원";
    private static final String UNKNOWN_NAME = "이름 없음";

    private final MinutesAccessService minutesAccessService;
    private final MeetingMinutesTranscriptRepository transcriptRepository;
    private final MeetingMinutesSegmentRepository segmentRepository;
    private final MinutesRepository minutesRepository;
    private final ObjectMapper objectMapper;

    public MeetingMinutesResponseDTO findMeetingMinutes(Long meetingId, Long loginMemberId) {
        AccessibleMeeting accessibleMeeting = minutesAccessService.findAccessibleMeeting(meetingId, loginMemberId);
        List<MeetingParticipant> participants = accessibleMeeting.participants();
        Map<Long, MeetingParticipant> participantsById = participants.stream()
                .collect(Collectors.toMap(MeetingParticipant::getId, Function.identity()));
        MinutesDTO minutes = findMinutes(meetingId, participantsById);
        MeetingParticipant viewer = accessibleMeeting.loginParticipant();
        boolean canEdit = MinutesAccessService.canRead(viewer)
                && !MinutesAccessService.isWithdrawn(viewer)
                && minutes.getStatus() == MinutesStatus.COMPLETED;

        return new MeetingMinutesResponseDTO(
                toMeetingDTO(accessibleMeeting.meeting(), participants),
                findTranscript(meetingId),
                minutes,
                new ViewerDTO(viewer.getId(), displayName(viewer), canEdit));
    }

    private MeetingDTO toMeetingDTO(Meeting meeting, List<MeetingParticipant> participants) {
        ParticipantNameDTO host = participants.stream()
                .filter(p -> p.getRole() == ParticipantRole.HOST)
                .findFirst()
                .map(this::toParticipantNameDTO)
                .orElse(null);
        List<ParticipantDTO> participantDTOs = participants.stream()
                .filter(MinutesAccessService::canRead)
                .map(p -> new ParticipantDTO(p.getId(), displayName(p), p.getRole().name(), p.getJoinedAt()))
                .toList();
        String roomName = meeting.getMeetingRoom() == null ? null : meeting.getMeetingRoom().getName();
        return new MeetingDTO(meeting.getId(), meeting.getTitle(), meeting.getStatus().name(),
                meeting.getStartAt(), meeting.getEndAt(), roomName, meeting.getLocation(), meeting.getAgenda(),
                host, participantDTOs);
    }

    private TranscriptDTO findTranscript(Long meetingId) {
        List<Transcript> transcripts = transcriptRepository.findAllWithRecordingByMeetingId(meetingId);
        TranscriptStatus status = aggregateStatus(transcripts);
        if (status == null) {
            return new TranscriptDTO(null, null);
        }
        if (status != TranscriptStatus.DONE) {
            return new TranscriptDTO(status.name(), null);
        }
        List<SegmentDTO> segments = segmentRepository.findAllByTranscriptIds(
                        transcripts.stream().map(Transcript::getId).toList()).stream()
                .map(s -> new SegmentDTO(s.getId(), s.getTranscript().getRecording().getId(),
                        s.getStartMs(), s.getEndMs(), s.getContent()))
                .toList();
        return new TranscriptDTO(status.name(), segments);
    }

    private TranscriptStatus aggregateStatus(List<Transcript> transcripts) {
        if (transcripts.isEmpty()) {
            return null;
        }
        if (transcripts.stream().anyMatch(t -> t.getStatus() == TranscriptStatus.PROCESSING)) {
            return TranscriptStatus.PROCESSING;
        }
        if (transcripts.stream().anyMatch(t -> t.getStatus() == TranscriptStatus.FAILED)) {
            return TranscriptStatus.FAILED;
        }
        return TranscriptStatus.DONE;
    }

    private MinutesDTO findMinutes(Long meetingId, Map<Long, MeetingParticipant> participantsById) {
        Minutes minutes = minutesRepository.findByMeetingId(meetingId).orElse(null);
        if (minutes == null || minutes.getStatus() != MinutesStatus.COMPLETED) {
            return new MinutesDTO(minutes == null ? null : minutes.getStatus(), null, null, null, null);
        }
        MeetingParticipant editor = minutes.getLastEditor() == null
                ? null : participantsById.get(minutes.getLastEditor().getId());
        JsonNode content = minutes.getContent() == null ? null : objectMapper.readTree(minutes.getContent());
        return new MinutesDTO(minutes.getStatus(), content, minutes.getVersion(),
                editor == null ? null : toParticipantNameDTO(editor), minutes.getUpdatedAt());
    }

    private ParticipantNameDTO toParticipantNameDTO(MeetingParticipant participant) {
        return new ParticipantNameDTO(participant.getId(), displayName(participant));
    }

    private String displayName(MeetingParticipant participant) {
        Member member = participant.getMember();
        if (MinutesAccessService.isWithdrawn(participant)) {
            return WITHDRAWN_NAME;
        }
        if (member.getName() != null && !member.getName().isBlank()) {
            return member.getName();
        }
        if (member.getNickname() != null && !member.getNickname().isBlank()) {
            return member.getNickname();
        }
        return UNKNOWN_NAME;
    }
}
