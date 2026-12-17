package sevendwarfs.minty.minty.minutes.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class MinutesPublishRequestDTO {

    @NotNull
    private Integer baseVersion;
}
