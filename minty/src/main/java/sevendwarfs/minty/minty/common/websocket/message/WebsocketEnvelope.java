package sevendwarfs.minty.minty.common.websocket.message;

import tools.jackson.databind.JsonNode;

//웹소켓 공통 메세지 형식
public record WebsocketEnvelope (
        String domain,    //각 도메인( ex) BROADCAST, CHAT 등)으로 넘기는  구분값
        String type,      // 각 도메인에서  넘겨서 처리해야할 구분값 ( ex) JOIN, OFFER, ANSWER, ICE 등)
        String requestId, // 요청.응답,에러
        JsonNode payload  // 실제 데이터
){
}
