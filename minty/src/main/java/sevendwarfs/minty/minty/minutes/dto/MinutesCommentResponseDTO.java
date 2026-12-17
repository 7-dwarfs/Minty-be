package sevendwarfs.minty.minty.minutes.dto;

import java.time.LocalDateTime;
import java.util.List;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.EditorDTO;

public record MinutesCommentResponseDTO(Long commentId, String anchorId, String quotedText, String content,
        EditorDTO author,
        LocalDateTime createdAt, LocalDateTime updatedAt, boolean deleted, boolean mine,
        List<MinutesCommentResponseDTO> replies) {

    public record CreatedDTO(MinutesCommentResponseDTO comment, Integer version, Integer revisionNo,
            EditorDTO lastEditor, LocalDateTime updatedAt) {
    }
}
