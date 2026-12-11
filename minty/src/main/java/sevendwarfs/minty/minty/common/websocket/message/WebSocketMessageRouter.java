package sevendwarfs.minty.minty.common.websocket.message;

import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class WebSocketMessageRouter {

    /*
     * 도메인 이름을 Key로 사용하고,
     * 해당 도메인의 메시지를 처리할 Handler를 Value로 저장한다.
     *
     * 예:
     * "BROADCAST" → BroadcastMessageHandler
     * "CHAT"      → ChatMessageHandler
     */
    private final Map<String, WebSocketDomainHandler> handlers;

    /*
     * Spring이 WebSocketDomainHandler를 구현한 모든 Bean을
     * List 형태로 생성자에 주입한다.
     *
     * 현재 구현체가 없어도 빈 List가 전달되며,
     * 이후 BroadcastMessageHandler 등을 구현하면 자동으로 주입된다.
     */
    public WebSocketMessageRouter(
        List<WebSocketDomainHandler> handlerList
    ) {
        Map<String, WebSocketDomainHandler> handlerMap =
            new HashMap<>();

        /*
         * 각 Handler가 담당하는 도메인 이름을 Key로 등록한다.
         */
        for (WebSocketDomainHandler handler : handlerList) {
            handlerMap.put(
                handler.getDomain(),
                handler
            );
        }

        this.handlers = handlerMap;
    }

    /*
     * 수신한 메시지의 domain 값을 확인하여
     * 해당 도메인을 담당하는 Handler로 전달한다.
     */
    public void route(
        ClientSession sender,
        WebsocketEnvelope envelope
    ) throws IOException {

        String domain = envelope.domain();

        WebSocketDomainHandler handler =
            handlers.get(domain);

        /*
         * domain을 담당하는 Handler가 없으면
         * 현재는 별도의 에러 응답 없이 처리를 종료한다.
         */
        if (handler == null) {
            return;
        }

        /*
         * 메시지를 보낸 클라이언트 정보와 수신한 메시지를
         * 해당 도메인의 Handler로 전달한다.
         */
        handler.handle(sender, envelope);
    }

    public void onDisconnect(
        ClientSession session
    ) throws IOException {
        for (WebSocketDomainHandler handler
            : handlers.values()) {
            handler.onDisconnect(session);
        }
    }
}
