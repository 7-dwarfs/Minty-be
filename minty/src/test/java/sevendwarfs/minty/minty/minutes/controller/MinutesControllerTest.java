package sevendwarfs.minty.minty.minutes.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.service.MinutesService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MinutesController.class)
@WithMockUser
class MinutesControllerTest {

    private static final long MEETING_ID = 42L;
    private static final String TIPTAP_DOCUMENT_JSON = """
            {
              "type": "doc",
              "content": [
                {
                  "type": "paragraph",
                  "content": [{"type": "text", "text": "회의록 본문"}]
                }
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MinutesService minutesService;

    private final JsonMapper jsonMapper = JsonMapper.shared();

    @Test
    @DisplayName("회의 ID 경로로 회의록을 조회하면 200과 회의록을 반환한다")
    void findMinutes_mapsMeetingIdPath() throws Exception {
        // given
        JsonNode document = jsonMapper.readTree(TIPTAP_DOCUMENT_JSON);
        given(minutesService.findMinutes(MEETING_ID)).willReturn(MinutesResponse.of(document));

        // when & then
        mockMvc.perform(get("/api/meetings/{meetingId}/minutes", MEETING_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.content.type").value("doc"));

        verify(minutesService).findMinutes(MEETING_ID);
    }

    @Test
    @DisplayName("회의 ID 경로의 재시도 요청은 200을 반환하고 같은 회의 ID로 생성을 요청한다")
    void retry_mapsMeetingIdPath() throws Exception {
        // given
        JsonNode document = jsonMapper.readTree(TIPTAP_DOCUMENT_JSON);
        given(minutesService.generate(MEETING_ID)).willReturn(MinutesResponse.of(document));

        // when & then
        mockMvc.perform(post("/api/meetings/{meetingId}/minutes/retry", MEETING_ID).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.content.type").value("doc"));

        verify(minutesService).generate(MEETING_ID);
    }
}
