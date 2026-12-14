package sevendwarfs.minty.minty.minutes.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.TranscriptDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ViewerDTO;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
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
    private static final String TRANSCRIPT_SEPARATOR = "\n";

    private final MinutesAccessService minutesAccessService;
    private final MeetingMinutesTranscriptRepository transcriptRepository;
    private final MinutesRepository minutesRepository;
    private final ObjectMapper objectMapper;

    public MeetingMinutesResponseDTO findMeetingMinutes(Long meetingId, Long loginMemberId) {
        AccessibleMeeting accessibleMeeting = minutesAccessService.findAccessibleMeeting(meetingId, loginMemberId);
        List<MeetingParticipant> participants = accessibleMeeting.participants();
        //participants의 List에 들어있는 데이터를 순서대로 처리하기 위해 Stream 생성
        // 결과를 Map으로 수집하여 collect()로 처리, 참여자ID(!= 회원ID)를 Key, Function.identity를 통해 참여자 객체 자체를 Value로 반환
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
        return new TranscriptDTO(status.name(), joinContents(transcripts));
    }

    // 임시안: 복수 녹음의 전문은 녹음 ID 순서대로 개행으로 잇고, 전문이 없는 행은 건너뛴다.
    private String joinContents(List<Transcript> transcripts) {
        List<String> contents = transcripts.stream()
                .map(Transcript::getContent)
                .filter(Objects::nonNull)
                .toList();
        return contents.isEmpty() ? null : String.join(TRANSCRIPT_SEPARATOR, contents);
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

    // 회의록을 조회하고, 기존 참여자 정보에서 마지막 수정자를 찾아 응답 객체를 만든다.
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

    //화면 하단에 표시되는 수정됨 (이름)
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
