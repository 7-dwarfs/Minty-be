package sevendwarfs.minty.minty.minutes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class MinutesCommentBodyRequestDTO {

    @NotBlank
    @Size(max = 2000)
    private String body;
}
