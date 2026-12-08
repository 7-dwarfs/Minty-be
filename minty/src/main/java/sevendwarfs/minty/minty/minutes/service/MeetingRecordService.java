package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.service.MeetingAccessService;
import sevendwarfs.minty.minty.meeting.service.MeetingAccessService.AccessibleMeeting;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ActionItemDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.DecisionDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.MeetingDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ParticipantDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ParticipantNameDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.SegmentDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.TranscriptDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesActionItem;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MinutesActionItemRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesDecisionRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.transcript.entity.Transcript;
import sevendwarfs.minty.minty.transcript.entity.TranscriptSegment;
import sevendwarfs.minty.minty.transcript.entity.TranscriptStatus;
import sevendwarfs.minty.minty.transcript.repository.TranscriptRepository;
import sevendwarfs.minty.minty.transcript.repository.TranscriptSegmentRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingRecordService {

    private static final String WITHDRAWN_NAME = "탈퇴한 회원";
    private static final String UNKNOWN_NAME = "이름 없음";

    private final MeetingAccessService meetingAccessService;
    private final TranscriptRepository transcriptRepository;
    private final TranscriptSegmentRepository transcriptSegmentRepository;
    private final MinutesRepository minutesRepository;
    private final MinutesDecisionRepository minutesDecisionRepository;
    private final MinutesActionItemRepository minutesActionItemRepository;

    public MeetingRecordResponseDTO findMeetingRecord(Long meetingId, Long loginMemberId) {
        AccessibleMeeting accessibleMeeting = meetingAccessService.findAccessibleMeeting(meetingId, loginMemberId);
        Meeting meeting = accessibleMeeting.getMeeting();
        List<MeetingParticipant> participants = accessibleMeeting.getParticipants();
        Map<Long, MeetingParticipant> participantsById = participants.stream()
                .collect(Collectors.toMap(MeetingParticipant::getId, Function.identity()));

        return new MeetingRecordResponseDTO(
                toMeetingDTO(meeting, participants),
                findTranscript(meetingId, participantsById),
                findMinutes(meetingId, participantsById));
    }

    private boolean canRead(MeetingParticipant participant) {
        return participant.getRole() == ParticipantRole.HOST
                || participant.getInviteStatus() == InviteStatus.ACCEPTED;
    }

    private MeetingDTO toMeetingDTO(Meeting meeting, List<MeetingParticipant> participants) {
        ParticipantNameDTO host = participants.stream()
                .filter(p -> p.getRole() == ParticipantRole.HOST)
                .findFirst()
                .map(this::toParticipantNameDTO)
                .orElse(null);
        List<ParticipantDTO> participantDTOs = participants.stream()
                .filter(this::canRead)
                .map(p -> new ParticipantDTO(p.getId(), displayName(p.getMember()), p.getRole(), p.getJoinedAt()))
                .toList();
        return new MeetingDTO(meeting.getId(), meeting.getTitle(), meeting.getMeetingType(), meeting.getStatus(),
                meeting.getStartAt(), meeting.getEndAt(),
                meeting.getMeetingRoom() == null ? null : meeting.getMeetingRoom().getName(),
                meeting.getLocation(), meeting.getAgenda(), host, participantDTOs);
    }

    private TranscriptDTO findTranscript(Long meetingId, Map<Long, MeetingParticipant> participantsById) {
        List<Transcript> transcripts = transcriptRepository.findRecordTranscripts(meetingId);
        TranscriptStatus status = aggregateStatus(transcripts);
        if (status != TranscriptStatus.DONE) {
            return new TranscriptDTO(status, null);
        }
        Map<Long, Long> recordingIds = transcripts.stream().collect(Collectors.toMap(
                Transcript::getId, transcript -> transcript.getRecording().getId()));
        List<SegmentDTO> segments = transcriptSegmentRepository.findRecordSegments(
                        transcripts.stream().map(Transcript::getId).toList()).stream()
                .map(segment -> toSegmentDTO(segment, recordingIds, participantsById))
                .toList();
        return new TranscriptDTO(status, segments);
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

    private SegmentDTO toSegmentDTO(TranscriptSegment segment, Map<Long, Long> recordingIds,
            Map<Long, MeetingParticipant> participantsById) {
        Long speakerId = segment.getSpeaker() == null ? null : segment.getSpeaker().getId();
        MeetingParticipant speaker = participantsById.get(speakerId);
        String speakerName = speaker == null ? segment.getSpeakerLabel() : displayName(speaker.getMember());
        return new SegmentDTO(segment.getId(), recordingIds.get(segment.getTranscript().getId()),
                speakerId, speakerName, segment.getStartMs(), segment.getEndMs(), segment.getContent());
    }

    private MinutesDTO findMinutes(Long meetingId, Map<Long, MeetingParticipant> participantsById) {
        Minutes minutes = minutesRepository.findByMeetingId(meetingId).orElse(null);
        if (minutes == null || minutes.getStatus() != MinutesStatus.DONE) {
            return new MinutesDTO(minutes == null ? null : minutes.getStatus(), null, null, null, null, null, null);
        }
        List<DecisionDTO> decisions = minutesDecisionRepository
                .findAllByMinutesIdOrderBySortOrderAscIdAsc(minutes.getId()).stream()
                .map(decision -> new DecisionDTO(decision.getId(), decision.getContent(), decision.getSortOrder()))
                .toList();
        List<ActionItemDTO> actionItems = minutesActionItemRepository
                .findAllByMinutesIdOrderBySortOrderAscIdAsc(minutes.getId()).stream()
                .map(item -> toActionItemDTO(item, participantsById))
                .toList();
        Long editorId = minutes.getLastEditor() == null ? null : minutes.getLastEditor().getId();
        MeetingParticipant editor = participantsById.get(editorId);
        return new MinutesDTO(minutes.getStatus(), minutes.getSummary(), decisions, actionItems, minutes.getVersion(),
                editor == null ? null : toParticipantNameDTO(editor), minutes.getUpdatedAt());
    }

    private ActionItemDTO toActionItemDTO(MinutesActionItem item, Map<Long, MeetingParticipant> participantsById) {
        Long assigneeId = item.getAssignee() == null ? null : item.getAssignee().getId();
        MeetingParticipant assignee = participantsById.get(assigneeId);
        String assigneeName = assignee == null ? item.getAssigneeName() : displayName(assignee.getMember());
        return new ActionItemDTO(item.getId(), item.getContent(), assigneeId, assigneeName,
                item.getDueDate(), item.getSortOrder());
    }

    private ParticipantNameDTO toParticipantNameDTO(MeetingParticipant participant) {
        return new ParticipantNameDTO(participant.getId(), displayName(participant.getMember()));
    }

    private String displayName(Member member) {
        if (member.getStatus() == MemberStatus.WITHDRAWN) {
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

