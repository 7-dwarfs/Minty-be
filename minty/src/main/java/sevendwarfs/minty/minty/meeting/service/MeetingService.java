package sevendwarfs.minty.minty.meeting.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequest;
import sevendwarfs.minty.minty.meeting.dto.MeetingResponse;
import sevendwarfs.minty.minty.meeting.dto.MeetingUpdateRequest;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRoomRepository;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.notification.dto.NotificationResponse;
import sevendwarfs.minty.minty.notification.entity.NotificationType;
import sevendwarfs.minty.minty.notification.service.NotificationService;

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
    private final MemberRepository memberRepository;
    private final NotificationService notificationService;
    private final MeetingInvitationService meetingInvitationService;

    // 회의를 예약한다. 회의와 호스트·초대 참여자 행을 한 트랜잭션으로 저장한다.
    @Transactional
    public MeetingResponse createMeeting(MeetingCreateRequest request, Long hostId) {
        // TODO(#33): 시간 순서, 회의실 시간 겹침, 수용 인원, 장소(회의실/외부 중 하나) 검증 추가

        Member host = memberRepository.findById(hostId)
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

        List<Long> participantIds = request.getParticipantIds();
        if (participantIds != null && !participantIds.isEmpty()) {
            meetingInvitationService.saveInvitees(meeting, hostId, participantIds);
        }

        return MeetingResponse.from(meeting);
    }

    // 회의를 수정한다. 보내지 않은(null) 값은 바꾸지 않는다.
    // 조회한 엔티티의 값을 바꾸면 트랜잭션이 끝날 때 JPA가 UPDATE를 실행한다(변경 감지).
    @Transactional
    public MeetingResponse updateMeeting(Long meetingId, MeetingUpdateRequest request) {
        Meeting meeting = getMeeting(meetingId);
        // TODO(#42): 주최자나 참석자만 수정할 수 있게 권한 확인
        checkChangeable(meeting);
        // TODO(#33): 바뀐 시간·회의실·인원 검증 추가

        // 회의실 ID가 오면 내부 회의, 외부 장소가 오면 외부 회의로 바꾼다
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

        return MeetingResponse.from(meeting);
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

    // 끝났거나 취소된 회의는 수정·취소할 수 없다
    private void checkChangeable(Meeting meeting) {
        if (meeting.getStatus() == MeetingStatus.ENDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 끝난 회의입니다.");
        }
        if (meeting.getStatus() == MeetingStatus.CANCELED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 취소된 회의입니다.");
        }
    }

    /// 알림 보내는 메서드 (자기 자신==회의 생성자는 제외)
    private void sendMeetingNotifications(List<MeetingParticipant> participants, Meeting meeting,
            Member actor, NotificationType type, String message) {
        if (participants == null || participants.isEmpty()) {
            return;
        }
        for (MeetingParticipant participant : participants) {
            Member receiver = participant.getMember();
            if (receiver == null) {
                continue;
            }
            if (actor != null && receiver.getId() != null && receiver.getId().equals(actor.getId())) {
                continue;
            }
            NotificationResponse notification = notificationService.createNotification(
                receiver, meeting, actor, type, message);
            notificationService.sendNotification(receiver.getId(), notification);
        }
    }
}
