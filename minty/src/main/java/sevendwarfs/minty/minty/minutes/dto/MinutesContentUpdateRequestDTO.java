package sevendwarfs.minty.minty.minutes.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;

@Getter
@Setter
@NoArgsConstructor
public class MinutesContentUpdateRequestDTO {

    @NotNull
    private Integer baseVersion;

    @NotNull
    private JsonNode content;
}
