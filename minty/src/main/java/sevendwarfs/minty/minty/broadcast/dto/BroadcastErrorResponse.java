package sevendwarfs.minty.minty.broadcast.dto;

import sevendwarfs.minty.minty.broadcast.type.BroadcastJoinError;

/**
 * 방송 요청이 거절됐을 때 클라이언트에 보내는 오류 응답입니다.
 */
public record BroadcastErrorResponse(
    long meetingId,
    BroadcastJoinError code,
    String message
) {
    public static BroadcastErrorResponse of(
        long meetingId,
        BroadcastJoinError error
    ) {
        return new BroadcastErrorResponse(
            meetingId,
            error,
            error.getMessage()
        );
    }
}
