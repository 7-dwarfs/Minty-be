//package sevendwarfs.minty.minty.minutes.integration;
//
//import java.io.IOException;
//import java.nio.charset.StandardCharsets;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.mockito.ArgumentCaptor;
//import org.springframework.ai.chat.client.ChatClient;
//import org.springframework.ai.openai.OpenAiChatModel;
//import org.springframework.ai.openai.OpenAiChatOptions;
//import org.springframework.core.io.Resource;
//import org.springframework.test.util.ReflectionTestUtils;
//import sevendwarfs.minty.minty.minutes.service.MinutesForm;
//import tools.jackson.databind.JsonNode;
//import tools.jackson.databind.json.JsonMapper;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.anyString;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.never;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
//class MinutesAiClientTest {
//
//    private static final String TRANSCRIPT = "회의 전사 내용";
//    private static final String SYSTEM_PROMPT = "회의록 항목 시스템 프롬프트";
//    private static final String ONE_LINE_SYSTEM_PROMPT = "한줄 요약 시스템 프롬프트";
//    private static final String ONE_LINE = "회의 핵심을 한 줄로 요약했습니다.";
//    private static final String FENCED_ONE_LINE = "  ```json\n" + ONE_LINE + "\n```  ";
//    private static final String ITEMS_JSON = """
//            {
//              "summary": "회의에서 다음 일정을 정했습니다.",
//              "purposes": ["다음 분기 일정 논의"],
//              "discussions": ["배포 일정 조정"],
//              "decisions": ["다음 주 수요일에 배포"],
//              "openIssues": ["테스트 범위 확정"],
//              "actionItems": [
//                {"task": "배포 체크리스트 작성", "assignee": "김민수", "dueDate": "다음 주 화요일"}
//              ],
//              "nextMeetings": [
//                {"schedule": "다음 주 금요일 오후 3시", "agenda": "배포 결과 점검"}
//              ]
//            }
//            """;
//
//    private final ChatClient chatClient = mock(ChatClient.class);
//    private final JsonMapper jsonMapper = JsonMapper.shared();
//    private final Resource systemPrompt = mock(Resource.class);
//    private final Resource oneLinePrompt = mock(Resource.class);
//    private final ChatClient.ChatClientRequestSpec requestSpec =
//            mock(ChatClient.ChatClientRequestSpec.class);
//    private final ChatClient.CallResponseSpec responseSpec =
//            mock(ChatClient.CallResponseSpec.class);
//    private final MinutesAiClient minutesAiClient = new MinutesAiClient(chatClient, jsonMapper);
//
//    @BeforeEach
//    void setUp() throws IOException {
//        ReflectionTestUtils.setField(minutesAiClient, "systemPrompt", systemPrompt);
//        ReflectionTestUtils.setField(minutesAiClient, "oneLinePrompt", oneLinePrompt);
//        when(systemPrompt.getContentAsString(StandardCharsets.UTF_8)).thenReturn(SYSTEM_PROMPT);
//        when(oneLinePrompt.getContentAsString(StandardCharsets.UTF_8))
//                .thenReturn(ONE_LINE_SYSTEM_PROMPT);
//
//        when(chatClient.prompt()).thenReturn(requestSpec);
//        when(requestSpec.options(any(OpenAiChatOptions.Builder.class))).thenReturn(requestSpec);
//        when(requestSpec.system(anyString())).thenReturn(requestSpec);
//        when(requestSpec.user(anyString())).thenReturn(requestSpec);
//        when(requestSpec.call()).thenReturn(responseSpec);
//    }
//
//    @Test
//    @DisplayName("회의록 항목은 strict JSON Schema와 시스템 프롬프트로 요청하고 응답 JSON을 파싱한다")
//    void generateMinutes_usesStrictSchemaAndParsesResponse() {
//        // given
//        when(responseSpec.content()).thenReturn(ITEMS_JSON);
//
//        // when
//        JsonNode result = minutesAiClient.generateMinutes(TRANSCRIPT);
//
//        // then
//        assertThat(result).isEqualTo(jsonMapper.readTree(ITEMS_JSON));
//
//        ArgumentCaptor<OpenAiChatOptions.Builder> optionsCaptor =
//                ArgumentCaptor.forClass(OpenAiChatOptions.Builder.class);
//        verify(requestSpec).options(optionsCaptor.capture());
//        OpenAiChatOptions options = optionsCaptor.getValue().build();
//        assertThat(options.getResponseFormat()).isNotNull();
//        assertThat(options.getResponseFormat().getType())
//                .isEqualTo(OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA);
//        assertThat(options.getResponseFormat().getJsonSchema()).isEqualTo(MinutesForm.JSON_SCHEMA);
//        assertThat(options.getResponseFormat().getStrict()).isTrue();
//
//        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
//        verify(requestSpec).system(systemCaptor.capture());
//        assertThat(systemCaptor.getValue()).isEqualTo(SYSTEM_PROMPT);
//
//        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
//        verify(requestSpec).user(userCaptor.capture());
//        assertThat(userCaptor.getValue()).isEqualTo(TRANSCRIPT);
//    }
//
//    @Test
//    @DisplayName("한 줄 요약은 전용 시스템 프롬프트로 요청하고 코드 펜스를 제거해 반환한다")
//    void generateOneLineSummary_usesOneLinePrompt() {
//        // given
//        when(responseSpec.content()).thenReturn(FENCED_ONE_LINE);
//
//        // when
//        String oneLine = minutesAiClient.generateOneLineSummary(TRANSCRIPT);
//
//        // then
//        assertThat(oneLine).isEqualTo(ONE_LINE);
//        verify(requestSpec).system(ONE_LINE_SYSTEM_PROMPT);
//        verify(requestSpec).user(TRANSCRIPT);
//        verify(requestSpec, never()).options(any(OpenAiChatOptions.Builder.class));
//    }
//}
