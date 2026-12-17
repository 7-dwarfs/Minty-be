package sevendwarfs.minty.minty.minutes.dto;

import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import tools.jackson.databind.JsonNode;

@Getter
@AllArgsConstructor
// 프런트 엔드에 전달하는 최종 객체: FE에 API 응답 전달 객체
public class MeetingMinutesResponseDTO {

    private final MeetingDTO meeting;
    private final TranscriptDTO transcript;
    private final MinutesDTO minutes;
    private final ViewerDTO viewer;

    @Getter
    @AllArgsConstructor
    public static class MeetingDTO {

        private final Long meetingId;
        private final String title;
        private final String status;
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
        private final String role;
        private final LocalDateTime joinedAt;
    }

    @Getter
    @AllArgsConstructor
    public static class TranscriptDTO {

        private final String status;
        private final String content;
    }

    @Getter
    @AllArgsConstructor
    public static class MinutesDTO {

        private final MinutesStatus status;
        private final JsonNode content;
        private final Integer version;
        private final ParticipantNameDTO lastEditor;
        private final LocalDateTime updatedAt;
        private final LocalDateTime failedAt;
        private final LocalDateTime publishedAt;
        private final ParticipantNameDTO publishedBy;
    }

    @Getter
    @AllArgsConstructor
    public static class ViewerDTO {

        private final Long participantId;
        private final String name;
        private final boolean canEdit;
        private final boolean canPublish;
    }
}
