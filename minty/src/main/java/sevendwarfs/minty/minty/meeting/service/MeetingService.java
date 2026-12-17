package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingCalendarResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingCreateRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingDetailResponseDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantConflictRequestDTO;
import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantConflictResponseDTO;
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
    public MeetingResponseDTO createMeeting(MeetingCreateRequestDTO request, Long hostId) {
        meetingCreateValidator.validateMeetingTime(request.getStartAt(), request.getEndAt());
        meetingCreateValidator.validateParticipantLimit(request.getMaxParticipants(), request.getParticipantIds());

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

        Member host = memberRepository.findById(hostId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));

        MeetingRoom meetingRoom = null;
        if (hasRoom) {
            meetingRoom = getMeetingRoom(request.getMeetingRoomId());
            meetingCreateValidator.validateMeetingRoomOrganization(host, meetingRoom);
            checkRoom(meetingRoom, request.getMaxParticipants(), request.getStartAt(), request.getEndAt(), null);
        }

        // 폼에서 확인한 뒤에 다른 회의가 잡혔을 수 있어서 저장하기 전에 다시 확인한다
        if (!findConflictingMembers(hostId, request.getParticipantIds(), request.getStartAt(), request.getEndAt())
            .isEmpty()) {
            throw requestError(MeetingErrorCode.MEETING_PARTICIPANT_TIME_CONFLICT);
        }

        Meeting meeting = Meeting.builder()
            .host(host)
            .meetingRoom(meetingRoom)
            .title(request.getTitle())
            .location(request.getLocation())
            .locationDetail(blankToNull(request.getLocationDetail()))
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
            String message = createMeetingInvitationMessage(host, meeting);
            sendMeetingNotificationsAfterCommit(invitees, meeting, host, NotificationType.MEETING_INVITED, message);
        }

        return MeetingResponseDTO.from(meeting);
    }

    // 회의를 수정한다. 보내지 않은(null) 값은 바꾸지 않는다.
    // 조회한 엔티티의 값을 바꾸면 트랜잭션이 끝날 때 JPA가 UPDATE를 실행한다(변경 감지).
    @Transactional
    public MeetingResponseDTO updateMeeting(Long meetingId, MeetingUpdateRequestDTO request, Long memberId) {
        Meeting meeting = getMeeting(meetingId);
        checkHost(meeting, memberId);
        checkChangeable(meeting);
        // 바뀐 뒤의 값을 먼저 정한다. 보내지 않은 값은 지금 값을 쓴다.
        LocalDateTime startAt = request.getStartAt() != null ? request.getStartAt() : meeting.getStartAt();
        LocalDateTime endAt = request.getEndAt() != null ? request.getEndAt() : meeting.getEndAt();
        int maxParticipants = request.getMaxParticipants() != null
                ? request.getMaxParticipants() : meeting.getMaxParticipants();

        // 시작 시각을 바꿀 때는 예약할 때처럼 지난 시간으로 옮기지 못하게 한다
        if (request.getStartAt() != null) {
            meetingCreateValidator.validateMeetingTime(startAt, endAt);
        }

        // 최대 인원을 바꿀 때는 이미 참여한 인원보다 적게 줄이지 못하게 한다
        if (request.getMaxParticipants() != null) {
            checkParticipantCount(meeting.getId(), maxParticipants);
        }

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
        // 장소는 그대로 두고 상세 안내만 바꾸는 경우: 상세 안내는 외부 회의에만 쓴다
        boolean changeDetailOnly = !changeToRoom && !changeToLocation && request.getLocationDetail() != null;
        if (changeDetailOnly && meeting.getMeetingRoom() != null) {
            throw requestError(MeetingErrorCode.MEETING_INVALID_PLACE);
        }

        MeetingRoom meetingRoom = meeting.getMeetingRoom();
        if (changeToRoom) {
            meetingRoom = getMeetingRoom(request.getMeetingRoomId());
            // 회의실을 바꿀 때는 예약할 때처럼 호스트와 같은 소속의 회의실인지 확인한다
            meetingCreateValidator.validateMeetingRoomOrganization(meeting.getHost(), meetingRoom);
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
            meeting.changeToLocation(request.getLocation(), blankToNull(request.getLocationDetail()));
        } else if (changeDetailOnly) {
            meeting.changeLocationDetail(blankToNull(request.getLocationDetail()));
        }

        meeting.update(
            request.getTitle(),
            request.getStartAt(),
            request.getEndAt(),
            request.getMaxParticipants(),
            request.getAgenda(),
            request.getEventColor()
        );

        // 수정이 저장된 뒤 참여자에게 수정 알림을 보낸다
        sendMeetingNotificationsAfterCommit(findNotificationReceivers(meeting.getId()), meeting, meeting.getHost(),
            NotificationType.MEETING_UPDATED, "'" + meeting.getTitle() + "' 회의가 수정되었습니다.");

        return MeetingResponseDTO.from(meeting);
    }

    // 회의를 취소한다. 행은 지우지 않고 상태만 CANCELED로 바꾼다.
    @Transactional
    public void cancelMeeting(Long meetingId, Long memberId) {
        Meeting meeting = getMeeting(meetingId);
        checkHost(meeting, memberId);
        checkChangeable(meeting);

        meeting.cancel();

        // 취소가 저장된 뒤 참여자에게 취소 알림을 보낸다
        sendMeetingNotificationsAfterCommit(findNotificationReceivers(meeting.getId()), meeting, meeting.getHost(),
            NotificationType.MEETING_CANCELED, "'" + meeting.getTitle() + "' 회의가 취소되었습니다.");
    }

    // 캘린더에 보여 줄 내 회의(주최·참석)를 기간으로 찾는다.
    // 취소된 회의와, 내가 초대를 거절했거나 초대가 취소된 회의는 뺀다 (응답 대기·수락만 보여 준다).
    public List<MeetingCalendarResponseDTO> getCalendar(MeetingCalendarRequestDTO request, Long memberId) {
        // to 날짜의 회의까지 포함하도록 끝은 다음 날 0시로 잡는다
        LocalDateTime start = request.getFrom().atStartOfDay();
        LocalDateTime end = request.getTo().plusDays(1).atStartOfDay();

        return meetingParticipantRepository
            .findCalendar(memberId, List.of(InviteStatus.PENDING, InviteStatus.ACCEPTED),
                MeetingStatus.CANCELED, start, end)
            .stream()
            .map(MeetingCalendarResponseDTO::from)
            .toList();
    }

    // 예약 폼에서 고른 시간에 다른 회의가 있는 회원(로그인 회원 포함)을 찾는다.
    public List<MeetingParticipantConflictResponseDTO> findParticipantConflicts(
        MeetingParticipantConflictRequestDTO request, Long memberId) {
        checkTime(request.getStartAt(), request.getEndAt());

        return findConflictingMembers(memberId, request.getMemberIds(), request.getStartAt(), request.getEndAt())
            .stream()
            .map(MeetingParticipantConflictResponseDTO::from)
            .toList();
    }

    // 회의 상세를 조회한다. 주최자와 초대에 응답 대기·수락한 참여자만 볼 수 있다.
    public MeetingDetailResponseDTO getMeetingDetail(Long meetingId, Long memberId) {
        Meeting meeting = getMeeting(meetingId);
        List<MeetingParticipant> participants = meetingParticipantRepository.findAllWithMemberByMeetingId(meetingId);

        boolean canView = participants.stream()
            .filter(participant -> participant.getMember().getId().equals(memberId))
            .anyMatch(participant -> participant.getInviteStatus() == InviteStatus.PENDING
                || participant.getInviteStatus() == InviteStatus.ACCEPTED);
        if (!canView) {
            throw requestError(MeetingErrorCode.MEETING_ACCESS_DENIED);
        }

        return MeetingDetailResponseDTO.of(meeting, participants);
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

    // 최대 인원이 현재 참여 인원보다 적지 않은지 확인한다
    // 참여 인원은 주최자를 포함해 초대를 수락했거나 응답을 기다리는 참여자다 (거절·초대 취소는 빼고 센다)
    private void checkParticipantCount(Long meetingId, int maxParticipants) {
        long participantCount = meetingParticipantRepository.countByMeetingIdAndInviteStatusIn(
            meetingId, List.of(InviteStatus.PENDING, InviteStatus.ACCEPTED));
        if (maxParticipants < participantCount) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "최대 참여 인원은 현재 참여 인원(" + participantCount + "명)보다 적을 수 없습니다.");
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

    // 주최자와 참여자 중 그 시간에 다른 회의가 있는 회원을 찾는다.
    // 거절·초대 취소한 회의와, 취소됐거나 일찍 끝난 회의는 참석하지 않으므로 뺀다.
    private List<Member> findConflictingMembers(Long hostId, List<Long> participantIds,
                                                LocalDateTime startAt, LocalDateTime endAt) {
        Set<Long> memberIds = new HashSet<>();
        memberIds.add(hostId);
        if (participantIds != null) {
            memberIds.addAll(participantIds);
        }
        return meetingParticipantRepository.findMembersWithOverlappingMeeting(memberIds,
            List.of(InviteStatus.PENDING, InviteStatus.ACCEPTED),
            List.of(MeetingStatus.CANCELED, MeetingStatus.ENDED), startAt, endAt);
    }

    // 값이 있고 공백만 있는 게 아닌지 확인한다
    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    // 빈 문자열이나 공백만 있으면 null로 바꾼다 (DB가 상세 안내를 null이나 1자 이상으로만 받는다)
    private String blankToNull(String value) {
        return hasText(value) ? value : null;
    }

    private ResponseStatusException requestError(MeetingErrorCode error) {
        return new ResponseStatusException(error.getStatus(), error.getMessage());
    }

    // 주최자만 수정·취소할 수 있다. 끝난·취소된 회의인지보다 먼저 확인한다
    private void checkHost(Meeting meeting, Long memberId) {
        if (!meeting.getHost().getId().equals(memberId)) {
            throw requestError(MeetingErrorCode.MEETING_NOT_HOST);
        }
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

    // 회의 변경 알림을 받을 참여자를 찾는다. 초대 응답 대기·수락한 참여자만 받는다 (주최자는 보낼 때 뺀다).
    private List<MeetingParticipant> findNotificationReceivers(Long meetingId) {
        return meetingParticipantRepository.findAllWithMemberByMeetingId(meetingId).stream()
            .filter(participant -> participant.getInviteStatus() == InviteStatus.PENDING
                || participant.getInviteStatus() == InviteStatus.ACCEPTED)
            .toList();
    }

    // 트랜잭션이 커밋된 뒤에 알림을 보낸다. 저장이 실패하면 알림을 보내지 않는다.
    private void sendMeetingNotificationsAfterCommit(List<MeetingParticipant> participants, Meeting meeting,
            Member actor, NotificationType type, String message) {
        if (participants.isEmpty()) {
            return;
        }
        List<MeetingParticipant> receivers = List.copyOf(participants);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                sendMeetingNotifications(receivers, meeting, actor, type, message);
            }
        });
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
