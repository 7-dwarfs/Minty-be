package sevendwarfs.minty.minty.recording.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * 녹음 WebSocket START 메시지의 payload입니다.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
public class RecordingStreamStartRequestDTO {

    @ToString.Exclude
    private String ticket;
}
