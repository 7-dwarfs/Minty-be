package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingUpdateRequestDTO;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRoomRepository;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

/**
 * 회의 예약과 참석 권한, 상태 변경 등 핵심 회의 운영을 처리합니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingService {

    // TODO(#42): 로그인 연결 전까지 DB에 미리 넣은 더미 회원을 호스트로 쓴다
    private static final Long TEMP_HOST_ID = 1L;

    private final MeetingRepository meetingRepository;
    private final MeetingRoomRepository meetingRoomRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MemberRepository memberRepository;

    // 회의를 예약한다. 회의와 호스트 참여자 행을 한 트랜잭션으로 저장한다.
    @Transactional
    public MeetingResponseDTO createMeeting(MeetingCreateRequestDTO request) {
        // 1. 시간 순서
        checkTime(request.getStartAt(), request.getEndAt());

        // 2. 장소: 회의실과 외부 장소 중 하나만
        boolean hasRoom = request.getMeetingRoomId() != null;
        boolean hasLocation = hasText(request.getLocation());
        if (hasRoom == hasLocation) {
            throw requestError(MeetingErrorCode.MEETING_INVALID_PLACE);
        }
        // 상세 위치는 외부 회의일 때만 쓴다
        if (hasRoom && request.getLocationDetail() != null) {
            throw requestError(MeetingErrorCode.MEETING_INVALID_PLACE);
        }

        // TODO(#42): 로그인한 회원을 호스트로 연결
        Member host = memberRepository.findById(TEMP_HOST_ID)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));

        MeetingRoom meetingRoom = null;
        if (hasRoom) {
            meetingRoom = getMeetingRoom(request.getMeetingRoomId());
            checkRoom(meetingRoom, request.getMaxParticipants(), request.getStartAt(), request.getEndAt(), null);
        }

        Meeting meeting = Meeting.builder()
            .host(host)
            .meetingRoom(meetingRoom)
            .title(request.getTitle())
            .location(request.getLocation())
            .locationDetail(request.getLocationDetail())
            .maxParticipants(request.getMaxParticipants())
            .startAt(request.getStartAt())
            .endAt(request.getEndAt())
            .agenda(request.getAgenda())
            .build();
        meetingRepository.save(meeting);

        // 예약한 회원을 호스트 참여자로 저장한다. 호스트는 처음부터 ACCEPTED다.
        MeetingParticipant hostParticipant = MeetingParticipant.builder()
            .meeting(meeting)
            .member(host)
            .role(ParticipantRole.HOST)
            .inviteStatus(InviteStatus.ACCEPTED)
            .build();
        meetingParticipantRepository.save(hostParticipant);

        return MeetingResponseDTO.from(meeting);
    }

    // 회의를 수정한다. 보내지 않은(null) 값은 바꾸지 않는다.
    // 조회한 엔티티의 값을 바꾸면 트랜잭션이 끝날 때 JPA가 UPDATE를 실행한다(변경 감지).
    @Transactional
    public MeetingResponseDTO updateMeeting(Long meetingId, MeetingUpdateRequestDTO request) {
        Meeting meeting = getMeeting(meetingId);
        // TODO(#42): 주최자나 참석자만 수정할 수 있게 권한 확인
        checkChangeable(meeting);
        // 바뀐 뒤의 값을 먼저 정한다. 보내지 않은 값은 지금 값을 쓴다.
        LocalDateTime startAt = request.getStartAt() != null ? request.getStartAt() : meeting.getStartAt();
        LocalDateTime endAt = request.getEndAt() != null ? request.getEndAt() : meeting.getEndAt();
        int maxParticipants = request.getMaxParticipants() != null
                ? request.getMaxParticipants() : meeting.getMaxParticipants();

        // 1. 시간 순서
        checkTime(startAt, endAt);

        // 2. 장소: 회의실과 외부 장소를 동시에 보내면 안 된다
        boolean changeToRoom = request.getMeetingRoomId() != null;
        boolean changeToLocation = hasText(request.getLocation());
        if (changeToRoom && changeToLocation) {
            throw requestError(MeetingErrorCode.MEETING_INVALID_PLACE);
        }
        if (changeToRoom && request.getLocationDetail() != null) {
            throw requestError(MeetingErrorCode.MEETING_INVALID_PLACE);
        }

        MeetingRoom meetingRoom = meeting.getMeetingRoom();
        if (changeToRoom) {
            meetingRoom = getMeetingRoom(request.getMeetingRoomId());
        } else if (changeToLocation) {
            meetingRoom = null;
        }

        // 3. 수용 인원, 4. 회의실 시간 겹침 (자기 자신은 빼고 확인)
        if (meetingRoom != null) {
            checkRoom(meetingRoom, maxParticipants, startAt, endAt, meeting.getId());
        }

        // 장소를 바꾸는 경우: 회의실 ID가 오면 내부 회의, 외부 장소가 오면 외부 회의로 바꾼다
        if (changeToRoom) {
            meeting.changeToRoom(meetingRoom);
        } else if (changeToLocation) {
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
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."));
    }

    private MeetingRoom getMeetingRoom(Long meetingRoomId) {
        return meetingRoomRepository.findById(meetingRoomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회의실을 찾을 수 없습니다."));
    }

    // 종료 시각은 시작 시각보다 늦어야 한다
    private void checkTime(LocalDateTime startAt, LocalDateTime endAt) {
        if (!endAt.isAfter(startAt)) {
            throw requestError(MeetingErrorCode.MEETING_INVALID_TIME);
        }
    }

    // 회의실의 수용 인원과 시간 겹침을 확인한다
    private void checkRoom(MeetingRoom meetingRoom, int maxParticipants,
                           LocalDateTime startAt, LocalDateTime endAt, Long excludeMeetingId) {
        if (maxParticipants > meetingRoom.getCapacity()) {
            throw requestError(MeetingErrorCode.MEETING_EXCEEDS_ROOM_CAPACITY);
        }
        if (meetingRepository.existsOverlappingMeeting(meetingRoom.getId(), startAt, endAt, excludeMeetingId)) {
            throw requestError(MeetingErrorCode.MEETING_ROOM_TIME_CONFLICT);
        }
    }

    // 값이 있고 공백만 있는 게 아닌지 확인한다
    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private ResponseStatusException requestError(MeetingErrorCode error) {
        return new ResponseStatusException(error.getStatus(), error.getMessage());
    }

    // 끝났거나 취소된 회의는 수정·취소할 수 없다
    private void checkChangeable(Meeting meeting) {
        if (meeting.getStatus() == MeetingStatus.ENDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 끝난 회의입니다.");
        }
        if (meeting.getStatus() == MeetingStatus.CANCELED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 취소된 회의입니다.");
        }
    }
}
