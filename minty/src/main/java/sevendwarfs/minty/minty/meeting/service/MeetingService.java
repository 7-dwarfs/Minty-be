package sevendwarfs.minty.minty.meeting.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponseDTO;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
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
        // TODO(#33): 시간 순서, 회의실 시간 겹침, 수용 인원, 장소(회의실/외부 중 하나) 검증 추가

        // TODO(#42): 로그인한 회원을 호스트로 연결
        Member host = memberRepository.findById(TEMP_HOST_ID)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));

        // 회의실 ID가 있으면 내부 회의, 없으면 외부 회의
        MeetingRoom meetingRoom = null;
        if (request.getMeetingRoomId() != null) {
            meetingRoom = meetingRoomRepository.findById(request.getMeetingRoomId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회의실을 찾을 수 없습니다."));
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
}
