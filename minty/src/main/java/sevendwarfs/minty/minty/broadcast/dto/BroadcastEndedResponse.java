package sevendwarfs.minty.minty.broadcast.dto;

import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;

import java.time.LocalDateTime;

public record BroadcastEndedResponse(
    long meetingId
) {
}
