package sevendwarfs.minty.minty.common.security.jwt;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import sevendwarfs.minty.minty.common.dto.ApiResponse;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import tools.jackson.databind.ObjectMapper;

public final class JwtSecurityErrorResponse {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private JwtSecurityErrorResponse() {
    }

    public static void write(HttpServletResponse response, HttpStatus status, String code) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        ApiResponse<Map<String, String>> body = ApiResponse.of(status,
            Map.of("code", code, "detail", ""), ResponseMessage.FAILURE);
        OBJECT_MAPPER.writeValue(response.getWriter(), body);
    }
}
