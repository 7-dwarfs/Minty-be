package sevendwarfs.minty.minty.minutes.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.minutes.dto.MinutesPresenceRequestDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.EditorDTO;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.PresenceDTO;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesStateView;
import sevendwarfs.minty.minty.minutes.service.MinutesAccessService.AccessibleMeeting;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesPresenceService {

    private final MinutesAccessService accessService;
    private final MinutesRepository minutesRepository;
    private final MinutesPresenceStore store;

    public List<PresenceDTO> heartbeat(Long meetingId, Long memberId, MinutesPresenceRequestDTO request) {
        AccessibleMeeting access = accessService.findAccessibleMeeting(meetingId, memberId);
        requireEditable(meetingId);
        if (request.getBlockIndex() == null) {
            store.remove(meetingId, memberId, request.getSessionId());
        } else {
            store.put(meetingId, memberId, request.getSessionId(), request.getVersion(), request.getBlockIndex());
        }
        return others(meetingId, memberId, access.participants());
    }

    private void requireEditable(Long meetingId) {
        MinutesStateView state = minutesRepository.findStateByMeetingId(meetingId)
                .orElseThrow(() -> new MinutesException(MinutesErrorCode.MINUTES_NOT_FOUND));
        if (state.status() != MinutesStatus.COMPLETED) {
            throw new MinutesException(MinutesErrorCode.MINUTES_NOT_READY);
        }
        if (state.publishedAt() != null) {
            throw new MinutesException(MinutesErrorCode.MINUTES_PUBLISHED);
        }
    }

    // 지금도 열람 권한이 있는 참여자만, 이름은 서버가 정한다.
    private List<PresenceDTO> others(Long meetingId, Long memberId, List<MeetingParticipant> participants) {
        Map<Long, MinutesPresenceStore.Entry> latest = store.latestByMember(meetingId, memberId);
        return participants.stream()
                .filter(p -> MinutesAccessService.canRead(p) && !MinutesAccessService.isWithdrawn(p))
                .filter(p -> latest.containsKey(p.getMember().getId()))
                .map(p -> {
                    MinutesPresenceStore.Entry entry = latest.get(p.getMember().getId());
                    EditorDTO editor = MinutesParticipants.editor(p);
                    return new PresenceDTO(editor.participantId(), editor.name(), entry.version(),
                            entry.blockIndex());
                })
                .sorted(Comparator.comparing(PresenceDTO::participantId))
                .toList();
    }
}
