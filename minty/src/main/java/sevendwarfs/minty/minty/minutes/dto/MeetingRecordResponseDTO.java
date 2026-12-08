package sevendwarfs.minty.minty.minutes.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.MeetingType;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.transcript.entity.TranscriptStatus;

@Getter
@AllArgsConstructor
public class MeetingRecordResponseDTO {

    private final MeetingDTO meeting;
    private final TranscriptDTO transcript;
    private final MinutesDTO minutes;

    @Getter
    @AllArgsConstructor
    public static class MeetingDTO {

        private final Long meetingId;
        private final String title;
        private final MeetingType meetingType;
        private final MeetingStatus status;
        private final LocalDateTime startAt;
        private final LocalDateTime endAt;
        private final String roomName;
        private final String location;
        private final String agenda;
        private final ParticipantNameDTO host;
        private final List<ParticipantDTO> participants;
    }

    @Getter
    @AllArgsConstructor
    public static class ParticipantNameDTO {

        private final Long participantId;
        private final String name;
    }

    @Getter
    @AllArgsConstructor
    public static class ParticipantDTO {

        private final Long participantId;
        private final String name;
        private final ParticipantRole role;
        private final LocalDateTime joinedAt;
    }

    @Getter
    @AllArgsConstructor
    public static class TranscriptDTO {

        private final TranscriptStatus status;
        private final List<SegmentDTO> segments;
    }

    @Getter
    @AllArgsConstructor
    public static class SegmentDTO {

        private final Long segmentId;
        private final Long recordingId;
        private final Long speakerParticipantId;
        private final String speakerName;
        private final Integer startMs;
        private final Integer endMs;
        private final String content;
    }

    @Getter
    @AllArgsConstructor
    public static class MinutesDTO {

        private final MinutesStatus status;
        private final String summary;
        private final List<DecisionDTO> decisions;
        private final List<ActionItemDTO> actionItems;
        private final Integer version;
        private final ParticipantNameDTO lastEditor;
        private final LocalDateTime updatedAt;
    }

    @Getter
    @AllArgsConstructor
    public static class DecisionDTO {

        private final Long decisionId;
        private final String content;
        private final Integer sortOrder;
    }

    @Getter
    @AllArgsConstructor
    public static class ActionItemDTO {

        private final Long actionItemId;
        private final String content;
        private final Long assigneeParticipantId;
        private final String assigneeName;
        private final LocalDate dueDate;
        private final Integer sortOrder;
    }
}

