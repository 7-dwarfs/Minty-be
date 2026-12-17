package sevendwarfs.minty.minty.minutes.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class MinutesRestoreRequestDTO {

    @NotNull
    private Integer baseVersion;
}
