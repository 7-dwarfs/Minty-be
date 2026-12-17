package sevendwarfs.minty.minty.common.websocket.config;

import jakarta.servlet.ServletContext;
import jakarta.websocket.server.ServerContainer;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.util.StringUtils;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import sevendwarfs.minty.minty.common.websocket.handler.WebsocketConnectionHandler;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebsocketConfig implements WebSocketConfigurer {

    private final WebsocketConnectionHandler websocketConnectionHandler;

    @Value("${frontend.origin:}")
    private String frontendOrigin;

    // 이슈 #55의 메시지 크기 제한(64KB). 기본값 8KB에서는 큰 OFFER가 잘린다.
    private static final int MAX_MESSAGE_BUFFER_SIZE = 64 * 1024;

    /*
     * ServletServerContainerFactoryBean은 ServerContainer가 없는
     * Mock 환경(@SpringBootTest)에서 컨텍스트 로딩을 실패시키므로,
     * 컨테이너가 있을 때만 버퍼 크기를 설정한다.
     */
    @EventListener(ContextRefreshedEvent.class)
    public void configureMessageBufferSize(ContextRefreshedEvent event) {
        if (!(event.getApplicationContext()
                instanceof WebApplicationContext webContext)) {
            return;
        }
        ServletContext servletContext = webContext.getServletContext();
        if (servletContext == null) {
            return;
        }
        Object attribute = servletContext.getAttribute(
            "jakarta.websocket.server.ServerContainer");
        if (attribute instanceof ServerContainer container) {
            container.setDefaultMaxTextMessageBufferSize(
                MAX_MESSAGE_BUFFER_SIZE);
            container.setDefaultMaxBinaryMessageBufferSize(
                MAX_MESSAGE_BUFFER_SIZE);
        }
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        WebSocketHandlerRegistration registration =
                registry.addHandler(websocketConnectionHandler, "/ws");
        if (StringUtils.hasText(frontendOrigin)) {
            registration.setAllowedOrigins(frontendOrigin);
        }
    }
}
