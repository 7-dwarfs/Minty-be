package sevendwarfs.minty.minty.broadcast.dto;

import java.time.LocalDateTime;
import sevendwarfs.minty.minty.broadcast.type.BroadcastRole;

/**
 * 실시간 회의 화면이 입장 전에 조회하는 회의실 정보입니다.
 * mediaState는 송출방이 아직 없으면 null이고, startedAt은 주최자가
 * 처음 입장하기 전이면 null입니다.
 */
public record BroadcastRoomInfoResponseDTO(
    BroadcastRole role,
    String title,
    String organizer,
    long attendeeCount,
    LocalDateTime startedAt,
    LocalDateTime serverTime,
    MediaState mediaState
) {

    public record MediaState(
        boolean micEnabled,
        boolean screenEnabled
    ) {
    }
}
