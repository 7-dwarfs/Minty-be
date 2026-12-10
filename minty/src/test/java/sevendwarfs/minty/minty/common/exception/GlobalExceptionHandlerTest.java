package sevendwarfs.minty.minty.common.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GlobalExceptionHandlerTest.TestController.class)
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("지원하지 않는 요청 방식은 405 공통 실패 응답을 반환한다")
    void handleMethodNotAllowed() throws Exception {
        // given
        String path = "/test/errors";

        // when & then
        mockMvc.perform(get(path))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
                .andExpect(jsonPath("$.data.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.data.detail").isEmpty());
    }

    @Test
    @DisplayName("검증에 실패한 모든 필드를 반환하고 검증 메시지는 노출하지 않는다")
    void handleValidation_allFields() throws Exception {
        // given
        String request = "{\"title\":\"\",\"content\":\"\"}";

        // when & then
        mockMvc.perform(post("/test/errors").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.data.detail", containsInAnyOrder("title", "content")))
                .andExpect(content().string(not(containsString("노출하면 안 되는 검증 메시지"))));
    }

    @Test
    @DisplayName("잘못된 JSON은 원문을 노출하지 않고 400을 반환한다")
    void handleInvalidJson() throws Exception {
        // given
        String request = "{\"title\":\"노출하면 안 되는 내용\"";

        // when & then
        mockMvc.perform(post("/test/errors").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"))
                .andExpect(content().string(not(containsString("노출하면 안 되는 내용"))));
    }

    @Test
    @DisplayName("예상하지 못한 예외는 원인을 노출하지 않고 500을 반환한다")
    void handleUnexpectedException() throws Exception {
        // given
        String path = "/test/errors/unexpected";

        // when & then
        mockMvc.perform(get(path))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.data.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("노출하면 안 되는 내용"))));
    }

    @RestController
    static class TestController {

        @PostMapping("/test/errors")
        public void validate(@Valid @RequestBody TestRequestDTO request) {
        }

        @GetMapping("/test/errors/unexpected")
        public void fail() {
            throw new IllegalStateException("노출하면 안 되는 내용");
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    static class TestRequestDTO {

        @NotBlank(message = "노출하면 안 되는 검증 메시지")
        private String title;

        @NotBlank(message = "노출하면 안 되는 검증 메시지")
        private String content;
    }
}

