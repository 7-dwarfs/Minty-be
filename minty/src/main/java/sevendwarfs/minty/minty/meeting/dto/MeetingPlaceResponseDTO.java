package sevendwarfs.minty.minty.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class MeetingPlaceResponseDTO {

    private final String name;
    private final String address;
    private final double latitude;
    private final double longitude;
}
