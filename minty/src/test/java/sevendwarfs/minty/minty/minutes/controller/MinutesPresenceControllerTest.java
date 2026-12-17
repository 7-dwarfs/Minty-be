//package sevendwarfs.minty.minty.minutes.controller;

//import java.util.List;
//import java.util.stream.Stream;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.params.ParameterizedTest;
//import org.junit.jupiter.params.provider.MethodSource;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.MediaType;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.bean.override.mockito.MockitoBean;
//import org.springframework.test.web.servlet.MockMvc;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.minutes.dto.MinutesPresenceRequestDTO;
//import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.PresenceDTO;
//import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
//import sevendwarfs.minty.minty.minutes.exception.MinutesException;
//import sevendwarfs.minty.minty.minutes.service.MinutesPresenceService;

//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.eq;
//import static org.mockito.BDDMockito.given;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//@SpringBootTest
//@ActiveProfiles("test")
//@AutoConfigureMockMvc
//class MinutesPresenceControllerTest {

//    private static final String PATH = "/api/meetings/10/minutes/presence";

//    @Autowired
//    private MockMvc mockMvc;
//    @Autowired
//    private JwtTokenProvider tokenProvider;
//    @MockitoBean
//    private MinutesPresenceService presenceService;

//    @Test
//    @DisplayName("토큰의 회원 ID로 알리고 다른 참여자 배열을 세션 ID 없이 반환한다")
//    void heartbeat_success() throws Exception {
//        // given
//        given(presenceService.heartbeat(eq(10L), eq(7L), any(MinutesPresenceRequestDTO.class)))
//                .willReturn(List.of(new PresenceDTO(100L, "홍길동", 3, 4)));

//        // when & then
//        mockMvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, bearer(7L))
//                        .header("X-Member-Id", 99L)
//                        .contentType(MediaType.APPLICATION_JSON)
//                        .content("{\"sessionId\":\"tab_1-A\",\"version\":3,\"blockIndex\":2}"))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.data").isArray())
//                .andExpect(jsonPath("$.data.length()").value(1))
//                .andExpect(jsonPath("$.data[0].participantId").value(100))
//                .andExpect(jsonPath("$.data[0].name").value("홍길동"))
//                .andExpect(jsonPath("$.data[0].version").value(3))
//                .andExpect(jsonPath("$.data[0].blockIndex").value(4))
//                .andExpect(jsonPath("$.data[0].sessionId").doesNotExist());
//    }

//    @Test
//    @DisplayName("blockIndex가 null이어도 받아들인다")
//    void heartbeat_nullBlockIndex() throws Exception {
//        // given
//        given(presenceService.heartbeat(eq(10L), eq(7L), any(MinutesPresenceRequestDTO.class)))
//                .willReturn(List.of());

//        // when & then
//        mockMvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, bearer(7L))
//                        .contentType(MediaType.APPLICATION_JSON)
//                        .content("{\"sessionId\":\"tab\",\"version\":0,\"blockIndex\":null}"))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.data.length()").value(0));
//        verify(presenceService).heartbeat(eq(10L), eq(7L), any(MinutesPresenceRequestDTO.class));
//    }

//    @Test
//    @DisplayName("토큰이 없으면 401이고 서비스를 부르지 않는다")
//    void heartbeat_noToken() throws Exception {
//        // when & then
//        mockMvc.perform(post(PATH).header("X-Member-Id", 7L).contentType(MediaType.APPLICATION_JSON)
//                        .content("{\"sessionId\":\"tab\",\"version\":0,\"blockIndex\":1}"))
//                .andExpect(status().isUnauthorized());
//        verifyNoInteractions(presenceService);
//    }

//    @ParameterizedTest
//    @MethodSource("invalidBodies")
//    @DisplayName("요청 값이 범위를 벗어나면 400이고 서비스를 부르지 않는다")
//    void heartbeat_invalidBody(String body) throws Exception {
//        // when & then
//        mockMvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, bearer(7L))
//                        .contentType(MediaType.APPLICATION_JSON).content(body))
//                .andExpect(status().isBadRequest())
//                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
//        verifyNoInteractions(presenceService);
//    }

//    static Stream<String> invalidBodies() {
//        return Stream.of(
//                "{\"version\":0,\"blockIndex\":1}",
//                "{\"sessionId\":\"\",\"version\":0,\"blockIndex\":1}",
//                "{\"sessionId\":\"" + "a".repeat(65) + "\",\"version\":0,\"blockIndex\":1}",
//                "{\"sessionId\":\"한글\",\"version\":0,\"blockIndex\":1}",
//                "{\"sessionId\":\"a b\",\"version\":0,\"blockIndex\":1}",
//                "{\"sessionId\":\"tab\",\"blockIndex\":1}",
//                "{\"sessionId\":\"tab\",\"version\":-1,\"blockIndex\":1}",
//                "{\"sessionId\":\"tab\",\"version\":0,\"blockIndex\":-1}",
//                "{\"sessionId\":\"tab\",\"version\":0,\"blockIndex\":100001}",
//                "{\"sessionId\":\"tab\",\"version\":\"x\",\"blockIndex\":1}",
//                "not-json");
//    }

//    @Test
//    @DisplayName("서비스가 던진 403, 404, 409를 그대로 응답한다")
//    void heartbeat_serviceErrors() throws Exception {
//        // given
//        given(presenceService.heartbeat(eq(10L), eq(7L), any(MinutesPresenceRequestDTO.class)))
//                .willThrow(new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED))
//                .willThrow(new MinutesException(MinutesErrorCode.MINUTES_NOT_FOUND))
//                .willThrow(new MinutesException(MinutesErrorCode.MINUTES_PUBLISHED));

//        // when & then
//        for (int expected : new int[] {403, 404, 409}) {
//            mockMvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, bearer(7L))
//                            .contentType(MediaType.APPLICATION_JSON)
//                            .content("{\"sessionId\":\"tab\",\"version\":0,\"blockIndex\":1}"))
//                    .andExpect(status().is(expected));
//        }
//    }

//    private String bearer(Long memberId) {
//        return JwtTokenProvider.BEARER_PREFIX + tokenProvider.createAccessToken(memberId);
//    }
//}
