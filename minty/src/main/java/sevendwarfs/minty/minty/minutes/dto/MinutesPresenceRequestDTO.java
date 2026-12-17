package sevendwarfs.minty.minty.minutes.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class MinutesPresenceRequestDTO {

    public static final int MAX_BLOCK_INDEX = 100_000;

    @NotNull
    @Pattern(regexp = "[A-Za-z0-9_-]{1,64}")
    private String sessionId;

    @NotNull
    @Min(0)
    private Integer version;

    @Min(0)
    @Max(MAX_BLOCK_INDEX)
    private Integer blockIndex;
}
