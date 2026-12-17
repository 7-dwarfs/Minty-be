package sevendwarfs.minty.minty.minutes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;

@Getter
@Setter
@NoArgsConstructor
public class MinutesCommentCreateRequestDTO {

    @NotNull
    private Integer baseVersion;

    @NotNull
    private JsonNode content;

    @NotNull
    @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    private String anchorId;

    @NotBlank
    @Size(max = 2000)
    private String body;
}
