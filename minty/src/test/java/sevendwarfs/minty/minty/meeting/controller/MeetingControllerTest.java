package sevendwarfs.minty.minty.meeting.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.meeting.service.MeetingService;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 실제 보안 체인과 JWT 필터를 거쳐 회의 예외 처리기의 응답 형식을 확인한다.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MeetingControllerTest {

    private static final String CONFLICT_REASON = "이 시간에는 이미 예약된 회의실입니다. 다른 회의실이나 시간을 골라 주세요.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private MeetingService meetingService;

    private String bearerToken;

    @BeforeEach
    void setUp() {
        bearerToken = "Bearer " + jwtTokenProvider.createAccessToken(1L);
    }

    @Test
    @DisplayName("서비스가 409를 던지면 공통 응답 형식으로 상태 코드와 문구를 반환한다")
    void returnsServiceErrorReason() throws Exception {
        given(meetingService.createMeeting(any(), any()))
            .willThrow(new ResponseStatusException(HttpStatus.CONFLICT, CONFLICT_REASON));

        mockMvc.perform(post("/api/meetings")
                .header(HttpHeaders.AUTHORIZATION, bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody("주간 회의", "2026-12-20T14:00:00")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
            .andExpect(jsonPath("$.data.reason").value(CONFLICT_REASON))
            .andExpect(jsonPath("$.data.field").value(nullValue()));
    }

    @Test
    @DisplayName("입력값 검증에 실패하면 400과 실패한 필드, 문구를 반환한다")
    void returnsValidationReason() throws Exception {
        mockMvc.perform(post("/api/meetings")
                .header(HttpHeaders.AUTHORIZATION, bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody("", "2026-12-20T14:00:00")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.data.reason").value("회의명은 필수 입력입니다."))
            .andExpect(jsonPath("$.data.field").value("title"));

        verifyNoInteractions(meetingService);
    }

    @Test
    @DisplayName("날짜 형식이 잘못된 요청이면 400과 형식 오류 문구를 반환한다")
    void returnsInvalidFormatReason() throws Exception {
        mockMvc.perform(post("/api/meetings")
                .header(HttpHeaders.AUTHORIZATION, bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody("주간 회의", "2026-20-20T14:00:00")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.data.reason").value("요청 형식이 올바르지 않습니다."));

        verifyNoInteractions(meetingService);
    }

    private String requestBody(String title, String startAt) {
        return """
            {
              "meetingRoomId": 1,
              "title": "%s",
              "startAt": "%s",
              "endAt": "2026-12-20T15:00:00",
              "maxParticipants": 4
            }
            """.formatted(title, startAt);
    }
}
