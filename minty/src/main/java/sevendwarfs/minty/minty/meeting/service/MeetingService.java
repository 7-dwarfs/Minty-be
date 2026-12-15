package sevendwarfs.minty.minty.meeting.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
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
@Slf4j
public class MeetingService {

    private final MeetingRepository meetingRepository;
    private final MeetingRoomRepository meetingRoomRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MemberRepository memberRepository;
    private final NotificationService notificationService;
    private final MeetingInvitationService meetingInvitationService;
    private final MeetingCreateValidator meetingCreateValidator;
    private final PlatformTransactionManager transactionManager;

    @Transactional
    public MeetingResponse createMeeting(MeetingCreateRequest request, Long hostId) {
        meetingCreateValidator.validateMeetingTime(request.getStartAt(), request.getEndAt());
        meetingCreateValidator.validateParticipantLimit(request.getMaxParticipants(), request.getParticipantIds());

        Member host = memberRepository.findById(hostId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));

        MeetingRoom meetingRoom = null;
        if (request.getMeetingRoomId() != null) {
            meetingRoom = meetingRoomRepository.findById(request.getMeetingRoomId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회의실을 찾을 수 없습니다."));
            meetingCreateValidator.validateMeetingRoomOrganization(host, meetingRoom);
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

        MeetingParticipant hostParticipant = MeetingParticipant.builder()
            .meeting(meeting)
            .member(host)
            .role(ParticipantRole.HOST)
            .inviteStatus(InviteStatus.ACCEPTED)
            .build();
        meetingParticipantRepository.save(hostParticipant);

        List<Long> participantIds = request.getParticipantIds();
        List<MeetingParticipant> invitees = List.of();
        if (participantIds != null && !participantIds.isEmpty()) {
            invitees = meetingInvitationService.saveInvitees(meeting, hostId, participantIds);
        }

        if (!invitees.isEmpty()) {
            List<MeetingParticipant> createdInvitees = List.copyOf(invitees);
            String message = createMeetingInvitationMessage(host, meeting);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendMeetingNotifications(createdInvitees, meeting, host, NotificationType.MEETING_INVITED, message);
                }
            });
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

    // 회의 초대 알림 문구를 만든다. 호스트 이름이 없으면 '주최자'로 표시한다.
    private String createMeetingInvitationMessage(Member host, Meeting meeting) {
        String hostName = host == null ? null : host.getName();
        if (hostName == null || hostName.isBlank()) {
            hostName = "주최자";
        }
        return hostName + "님이 " + meeting.getTitle() + " 회의에 초대했습니다.";
    }

    /// 알림 보내는 메서드 (자기 자신==회의 생성자는 제외)
    /// 참석자마다 새 트랜잭션에서 알림을 저장하고, 저장이 끝난 뒤에만 SSE로 보낸다.
    /// 한 참석자의 실패가 다른 참석자의 알림이나 회의 생성 응답에 영향을 주지 않는다.
    private void sendMeetingNotifications(List<MeetingParticipant> participants, Meeting meeting,
            Member actor, NotificationType type, String message) {
        if (participants == null || participants.isEmpty()) {
            return;
        }
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        for (MeetingParticipant participant : participants) {
            Member receiver = participant.getMember();
            if (receiver == null) {
                continue;
            }
            Long receiverId = receiver.getId();
            if (receiverId == null) {
                continue;
            }
            if (actor != null && actor.getId() != null && receiverId.equals(actor.getId())) {
                continue;
            }
            try {
                NotificationResponse notification = transactionTemplate.execute(status ->
                    notificationService.createNotification(receiver, meeting, actor, type, message));
                if (notification == null) {
                    continue;
                }
                notificationService.sendNotification(receiverId, notification);
            } catch (RuntimeException exception) {
                log.warn("회의 알림 처리에 실패했습니다. memberId={}, meetingId={}",
                    receiverId, meeting == null ? null : meeting.getId(), exception);
            }
        }
    }
}
