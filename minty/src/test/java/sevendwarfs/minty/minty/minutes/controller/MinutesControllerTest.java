//package sevendwarfs.minty.minty.minutes.controller;
//
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.params.ParameterizedTest;
//import org.junit.jupiter.params.provider.EnumSource;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
//import org.springframework.security.test.context.support.WithMockUser;
//import org.springframework.test.context.bean.override.mockito.MockitoBean;
//import org.springframework.test.web.servlet.MockMvc;
//import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
//import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
//import sevendwarfs.minty.minty.minutes.exception.MinutesContentException;
//import sevendwarfs.minty.minty.minutes.exception.MinutesNotFoundException;
//import sevendwarfs.minty.minty.minutes.service.MinutesService;
//import tools.jackson.databind.JsonNode;
//import tools.jackson.databind.json.JsonMapper;
//
//import static org.hamcrest.Matchers.nullValue;
//import static org.mockito.BDDMockito.given;
//import static org.mockito.Mockito.verify;
//import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//
//@WebMvcTest(MinutesController.class)
//@WithMockUser
//class MinutesControllerTest {
//
//    private static final long MEETING_ID = 42L;
//    private static final String TIPTAP_DOCUMENT_JSON = """
//            {
//              "type": "doc",
//              "content": [
//                {
//                  "type": "paragraph",
//                  "content": [{"type": "text", "text": "회의록 본문"}]
//                }
//              ]
//            }
//            """;
//
//    @Autowired
//    private MockMvc mockMvc;
//
//    @MockitoBean
//    private MinutesService minutesService;
//
//    private final JsonMapper jsonMapper = JsonMapper.shared();
//
//    @Test
//    @DisplayName("회의 ID 경로로 완료된 회의록을 조회하면 200과 COMPLETED 상태 및 본문을 반환한다")
//    void findMinutes_mapsMeetingIdPath() throws Exception {
//        // given
//        JsonNode document = jsonMapper.readTree(TIPTAP_DOCUMENT_JSON);
//        given(minutesService.findMinutes(MEETING_ID))
//                .willReturn(MinutesResponse.of(MinutesStatus.COMPLETED, document));
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/{meetingId}/minutes", MEETING_ID))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
//                .andExpect(jsonPath("$.data.content.type").value("doc"));
//
//        verify(minutesService).findMinutes(MEETING_ID);
//    }
//
//    @ParameterizedTest
//    @EnumSource(value = MinutesStatus.class, names = {"PENDING", "PROCESSING", "FAILED"})
//    @DisplayName("완료 전 회의록은 200과 현재 상태 및 null 본문을 반환한다")
//    void findMinutes_incompleteStatus(MinutesStatus status) throws Exception {
//        // given
//        given(minutesService.findMinutes(MEETING_ID)).willReturn(MinutesResponse.of(status, null));
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/{meetingId}/minutes", MEETING_ID))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.data.status").value(status.name()))
//                .andExpect(jsonPath("$.data.content").value(nullValue()));
//    }
//
//    @Test
//    @DisplayName("회의록이 없으면 404를 반환한다")
//    void findMinutes_notFound() throws Exception {
//        // given
//        given(minutesService.findMinutes(MEETING_ID)).willThrow(new MinutesNotFoundException(MEETING_ID));
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/{meetingId}/minutes", MEETING_ID))
//                .andExpect(status().isNotFound());
//    }
//
//    @Test
//    @DisplayName("완료된 회의록의 본문이 깨져 있으면 500을 반환한다")
//    void findMinutes_invalidCompletedContent() throws Exception {
//        // given
//        given(minutesService.findMinutes(MEETING_ID))
//                .willThrow(new MinutesContentException("완료된 회의록의 본문이 올바른 JSON이 아닙니다."));
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/{meetingId}/minutes", MEETING_ID))
//                .andExpect(status().isInternalServerError());
//    }
//
//    @Test
//    @DisplayName("회의 ID 경로의 재시도 요청은 200과 COMPLETED 상태 및 본문을 반환한다")
//    void retry_mapsMeetingIdPath() throws Exception {
//        // given
//        JsonNode document = jsonMapper.readTree(TIPTAP_DOCUMENT_JSON);
//        given(minutesService.generate(MEETING_ID))
//                .willReturn(MinutesResponse.of(MinutesStatus.COMPLETED, document));
//
//        // when & then
//        mockMvc.perform(post("/api/meetings/{meetingId}/minutes/retry", MEETING_ID).with(csrf()))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
//                .andExpect(jsonPath("$.data.content.type").value("doc"));
//
//        verify(minutesService).generate(MEETING_ID);
//    }
//
//    @Test
//    @DisplayName("재시도 중 회의록 생성이 실패하면 200과 FAILED 상태 및 null 본문을 반환한다")
//    void retry_generationFailure() throws Exception {
//        // given
//        given(minutesService.generate(MEETING_ID))
//                .willReturn(MinutesResponse.of(MinutesStatus.FAILED, null));
//
//        // when & then
//        mockMvc.perform(post("/api/meetings/{meetingId}/minutes/retry", MEETING_ID).with(csrf()))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.data.status").value("FAILED"))
//                .andExpect(jsonPath("$.data.content").value(nullValue()));
//
//        verify(minutesService).generate(MEETING_ID);
//    }
//}
