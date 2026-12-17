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
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.TranscriptDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ViewerDTO;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesContentException;
import sevendwarfs.minty.minty.minutes.repository.MeetingMinutesTranscriptRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;
import tools.jackson.core.JacksonException;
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
                && minutes.getStatus() == MinutesStatus.COMPLETED && minutes.getPublishedAt() == null;
        boolean canPublish = canEdit && viewer.getRole() == ParticipantRole.HOST;

        return new MeetingMinutesResponseDTO(
                toMeetingDTO(accessibleMeeting.meeting(), participants),
                findTranscript(meetingId),
                minutes,
                new ViewerDTO(viewer.getId(), displayName(viewer), canEdit, canPublish));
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
        Transcript transcript = transcriptRepository.findByMeetingId(meetingId).orElse(null);
        if (transcript == null) {
            return new TranscriptDTO(null, null);
        }
        return new TranscriptDTO(transcript.getStatus().name(),
                transcript.getStatus() == TranscriptStatus.DONE ? transcript.getContent() : null);
    }

    // 회의록을 조회하고, 기존 참여자 정보에서 마지막 수정자를 찾아 응답 객체를 만든다.
    private MinutesDTO findMinutes(Long meetingId, Map<Long, MeetingParticipant> participantsById) {
        Minutes minutes = minutesRepository.findByMeetingId(meetingId).orElse(null);
        if (minutes == null || minutes.getStatus() != MinutesStatus.COMPLETED) {
            boolean failed = minutes != null && minutes.getStatus() == MinutesStatus.FAILED;
            return new MinutesDTO(minutes == null ? null : minutes.getStatus(), null, null, null,
                    failed ? minutes.getUpdatedAt() : null, failed ? minutes.getFailedAt() : null, null, null);
        }
        MeetingParticipant editor = minutes.getLastEditor() == null
                ? null : participantsById.get(minutes.getLastEditor().getId());
        JsonNode content = readCompletedContent(minutes);
        Long publisherId = minutes.getPublishedBy() == null ? null : minutes.getPublishedBy().getId();
        MeetingParticipant publisher = participantsById.get(publisherId);
        return new MinutesDTO(minutes.getStatus(), content, minutes.getVersion(),
                editor == null ? null : toParticipantNameDTO(editor), minutes.getUpdatedAt(),
                null, minutes.getPublishedAt(), publisher == null ? null : toParticipantNameDTO(publisher));
    }

    private JsonNode readCompletedContent(Minutes minutes) {
        String rawContent = minutes.getContent();
        if (rawContent == null || rawContent.isBlank()) {
            throw new MinutesContentException("완료된 회의록의 본문이 없습니다. minutesId=" + minutes.getId());
        }
        JsonNode content;
        try {
            content = objectMapper.readTree(rawContent);
        } catch (JacksonException e) {
            throw new MinutesContentException("완료된 회의록의 본문이 올바른 JSON이 아닙니다. minutesId=" + minutes.getId(), e);
        }
        if (content == null || content.isNull()) {
            throw new MinutesContentException("완료된 회의록의 본문이 JSON null입니다. minutesId=" + minutes.getId());
        }
        return content;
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
