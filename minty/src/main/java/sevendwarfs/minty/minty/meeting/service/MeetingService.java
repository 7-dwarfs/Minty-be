package sevendwarfs.minty.minty.meeting.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.common.exception.BusinessException;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingUpdateRequestDTO;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRoomRepository;

/**
 * 회의 예약과 참석 권한, 상태 변경 등 핵심 회의 운영을 처리합니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingService {

    private final MeetingRepository meetingRepository;
    private final MeetingRoomRepository meetingRoomRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;

    // 회의를 예약한다. 회의와 호스트 참여자 행을 한 트랜잭션으로 저장한다.
    @Transactional
    public MeetingResponseDTO createMeeting(MeetingCreateRequestDTO request) {
        // TODO(#33): 시간 순서, 회의실 시간 겹침, 수용 인원, 장소(회의실/외부 중 하나) 검증 추가

        MeetingRoom meetingRoom = null;
        if (request.getMeetingRoomId() != null) {
            meetingRoom = getMeetingRoom(request.getMeetingRoomId());
        }

        Meeting meeting = new Meeting(
                meetingRoom,
                request.getLocation(),
                request.getLocationDetail(),
                request.getTitle(),
                request.getStartAt(),
                request.getEndAt(),
                request.getMaxParticipants(),
                request.getAgenda()
        );
        meetingRepository.save(meeting);

        // TODO(#42): 로그인한 회원을 호스트로 연결
        MeetingParticipant host = new MeetingParticipant(meeting, ParticipantRole.HOST);
        meetingParticipantRepository.save(host);

        return MeetingResponseDTO.from(meeting);
    }

    // 회의를 수정한다. 보내지 않은(null) 값은 바꾸지 않는다.
    @Transactional
    public MeetingResponseDTO updateMeeting(Long meetingId, MeetingUpdateRequestDTO request) {
        Meeting meeting = getMeeting(meetingId);
        // TODO(#42): 주최자나 참석자만 수정할 수 있게 권한 확인
        checkChangeable(meeting);
        // TODO(#33): 바뀐 시간·회의실·인원 검증 추가

        // 장소를 바꾸는 경우: 회의실 ID가 오면 내부 회의, 외부 장소가 오면 외부 회의로 바꾼다
        if (request.getMeetingRoomId() != null) {
            meeting.changeToRoom(getMeetingRoom(request.getMeetingRoomId()));
        } else if (request.getLocation() != null) {
            meeting.changeToLocation(request.getLocation(), request.getLocationDetail());
        }

        meeting.update(
                request.getTitle(),
                request.getStartAt(),
                request.getEndAt(),
                request.getMaxParticipants(),
                request.getAgenda(),
                request.getEventColor()
        );

        return MeetingResponseDTO.from(meeting);
    }

    // 회의를 취소한다. 행은 지우지 않고 상태만 CANCELED로 바꾼다.
    @Transactional
    public void cancelMeeting(Long meetingId) {
        Meeting meeting = getMeeting(meetingId);
        // TODO(#42): 주최자만 취소할 수 있게 권한 확인
        checkChangeable(meeting);

        meeting.cancel();
    }

    private Meeting getMeeting(Long meetingId) {
        return meetingRepository.findById(meetingId)
                .orElseThrow(() -> new BusinessException(MeetingErrorCode.MEETING_NOT_FOUND));
    }

    private MeetingRoom getMeetingRoom(Long meetingRoomId) {
        return meetingRoomRepository.findById(meetingRoomId)
                .orElseThrow(() -> new BusinessException(MeetingErrorCode.MEETING_ROOM_NOT_FOUND));
    }

    // 끝났거나 취소된 회의는 수정·취소할 수 없다
    private void checkChangeable(Meeting meeting) {
        if (meeting.getStatus() == MeetingStatus.ENDED) {
            throw new BusinessException(MeetingErrorCode.MEETING_ALREADY_ENDED);
        }
        if (meeting.getStatus() == MeetingStatus.CANCELED) {
            throw new BusinessException(MeetingErrorCode.MEETING_ALREADY_CANCELED);
        }
    }
}
