package sevendwarfs.minty.minty.broadcast.dto;

import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;

import java.time.LocalDateTime;

public record BroadcastMeetingEndResponseDTO(
    Long meetingId,
    LocalDateTime endedAt,
    MeetingStatus status
) {
}
