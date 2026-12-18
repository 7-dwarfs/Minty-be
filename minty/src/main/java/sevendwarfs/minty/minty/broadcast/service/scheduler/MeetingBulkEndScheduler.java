package sevendwarfs.minty.minty.broadcast.service.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.broadcast.repository.BroadcastMeetingAccessRepository;
import sevendwarfs.minty.minty.broadcast.room.BroadcastRoom;
import sevendwarfs.minty.minty.broadcast.service.BroadcastRoomManagingService;
import sevendwarfs.minty.minty.broadcast.service.BroadcastService;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.recording.service.RecordingStreamService;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class MeetingBulkEndScheduler {

    private final BroadcastMeetingAccessRepository broadcastRepository;
    private final BroadcastService broadcastService;
    private final BroadcastRoomManagingService broadcastRoomManagingService;
    private final RecordingStreamService recordingStreamService;

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void endAllOngoingMeetings() {

        List<Meeting> ongoingMeetings = broadcastRepository.findOngoingBroadcastMeetings();

        for (Meeting meeting : ongoingMeetings) {
            Optional<BroadcastRoom> existRoom = broadcastRoomManagingService.findRoom(meeting.getId());
            if(existRoom.isPresent()) {
                if (existRoom.get().getViewerPeerIds().isEmpty()) {
                    try {
                        broadcastService.endMeeting(meeting.getId(), meeting.getHost().getId());
                        // 녹음종료가 실패해도 회의는 정상적으로 종료되도록 방어코딩
                        try {
                            recordingStreamService.closeMeetingRecordings(meeting.getId());

                        } catch (RuntimeException e) {
                            log.warn("녹음 종료 실패 meetingId={}", meeting.getId(), e);
                        }
                    } catch (RuntimeException e) {
                        log.warn("회의 종료 실패 meetingId={}", meeting.getId(), e);
                    }
                }
            }
        }
    }
}
