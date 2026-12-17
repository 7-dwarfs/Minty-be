package sevendwarfs.minty.minty.minutes.dto;

import java.time.LocalDateTime;
import java.util.List;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import tools.jackson.databind.JsonNode;

public final class MinutesResponseDTO {

    private MinutesResponseDTO() {
    }

    public record EditorDTO(Long participantId, String name) {
    }

    public record PresenceDTO(Long participantId, String name, Integer version, Integer blockIndex) {
    }

    public record SaveDTO(Integer version, Integer revisionNo, EditorDTO lastEditor, LocalDateTime updatedAt) {
    }

    public record RestoreDTO(Integer version, Integer revisionNo, EditorDTO lastEditor,
            LocalDateTime updatedAt, JsonNode content) {
    }

    public record EditHistoryDTO(Integer revisionNo, boolean historySaved) {
    }

    public record PublishDTO(Integer version, LocalDateTime publishedAt, EditorDTO publishedBy) {
    }

    public enum HistoryKind {
        PUBLISH, VERSION, COMMENT, REPLY
    }

    public record HistoryItemDTO(HistoryKind kind, Integer versionNo, Integer revisionNo, Boolean current,
            RevisionChangeType changeType, Long commentId, String quotedText, EditorDTO actor, LocalDateTime at,
            String summary) {
    }

    public record HistoryDTO(List<HistoryItemDTO> items, boolean hasMore) {
    }

    public record CompareDTO(Integer revisionNo, JsonNode content) {
    }

    public record RevisionDTO(Integer revisionNo, RevisionChangeType changeType, EditorDTO editor,
            LocalDateTime createdAt, JsonNode content, CompareDTO compareTo) {
    }
}
