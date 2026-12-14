package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.Resource;
import org.springframework.test.util.ReflectionTestUtils;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MinutesServiceTest {

    private static final long MEETING_ID = 1L;
    private static final String TRANSCRIPT = "회의 전사 내용";
    private static final String SYSTEM_PROMPT = "회의록 항목 시스템 프롬프트";
    private static final String ONE_LINE_SYSTEM_PROMPT = "한줄 요약 시스템 프롬프트";
    private static final String ONE_LINE = "회의 핵심을 한 줄로 요약했습니다.";
    private static final String ITEMS_JSON = """
            {
              "summary": "회의에서 다음 일정을 정했습니다.",
              "purposes": ["다음 분기 일정 논의"],
              "discussions": ["배포 일정 조정"],
              "decisions": ["다음 주 수요일에 배포"],
              "openIssues": ["테스트 범위 확정"],
              "actionItems": [
                {"task": "배포 체크리스트 작성", "assignee": "김민수", "dueDate": "다음 주 화요일"}
              ],
              "nextMeetings": [
                {"schedule": "다음 주 금요일 오후 3시", "agenda": "배포 결과 점검"}
              ]
            }
            """;

    private final MinutesRepository minutesRepository = mock(MinutesRepository.class);
    private final ChatClient chatClient = mock(ChatClient.class);
    private final JsonMapper jsonMapper = JsonMapper.shared();
    private final EntityManager entityManager = mock(EntityManager.class);
    private final Resource systemPrompt = mock(Resource.class);
    private final Resource oneLinePrompt = mock(Resource.class);
    private final ChatClient.ChatClientRequestSpec requestSpec =
            mock(ChatClient.ChatClientRequestSpec.class);
    private final ChatClient.CallResponseSpec responseSpec =
            mock(ChatClient.CallResponseSpec.class);
    private final MinutesService minutesService = new MinutesService(
            minutesRepository, chatClient, jsonMapper, entityManager);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws IOException {
        ReflectionTestUtils.setField(minutesService, "systemPrompt", systemPrompt);
        ReflectionTestUtils.setField(minutesService, "oneLinePrompt", oneLinePrompt);
        when(systemPrompt.getContentAsString(StandardCharsets.UTF_8)).thenReturn(SYSTEM_PROMPT);
        when(oneLinePrompt.getContentAsString(StandardCharsets.UTF_8)).thenReturn(ONE_LINE_SYSTEM_PROMPT);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.Builder.class))).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);

        TypedQuery<String> transcriptQuery = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(String.class))).thenReturn(transcriptQuery);
        when(transcriptQuery.setParameter(anyString(), any())).thenReturn(transcriptQuery);
        when(transcriptQuery.getResultList()).thenReturn(List.of(TRANSCRIPT));

        when(entityManager.getReference(Meeting.class, MEETING_ID)).thenReturn(mock(Meeting.class));
        when(minutesRepository.findByMeetingId(MEETING_ID)).thenReturn(Optional.empty());
        when(minutesRepository.save(any(Minutes.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("AI가 돌려준 항목 JSON을 그대로 저장하고 완료 상태로 반환한다")
    void generate_itemsJson() throws Exception {
        // given
        when(responseSpec.content()).thenReturn(ITEMS_JSON, ONE_LINE);

        // when
        MinutesResponse response = minutesService.generate(MEETING_ID);

        // then
        JsonNode expected = jsonMapper.readTree(ITEMS_JSON);
        assertThat(response.getContent()).isEqualTo(expected);

        ArgumentCaptor<Minutes> minutesCaptor = ArgumentCaptor.forClass(Minutes.class);
        verify(minutesRepository, times(2)).save(minutesCaptor.capture());
        Minutes saved = minutesCaptor.getAllValues().get(1);
        assertThat(saved.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(saved.getOneLineSummary()).isEqualTo(ONE_LINE);
        assertThat(jsonMapper.readTree(saved.getContent())).isEqualTo(expected);

        ArgumentCaptor<OpenAiChatOptions.Builder> optionsCaptor =
                ArgumentCaptor.forClass(OpenAiChatOptions.Builder.class);
        verify(requestSpec).options(optionsCaptor.capture());
        OpenAiChatOptions options = optionsCaptor.getValue().build();
        assertThat(options.getResponseFormat()).isNotNull();
        assertThat(options.getResponseFormat().getType())
                .isEqualTo(OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA);
        assertThat(options.getResponseFormat().getJsonSchema()).isEqualTo(MinutesForm.JSON_SCHEMA);
        assertThat(options.getResponseFormat().getStrict()).isTrue();

        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        verify(requestSpec, times(2)).system(systemCaptor.capture());
        assertThat(systemCaptor.getAllValues())
                .containsExactly(SYSTEM_PROMPT, ONE_LINE_SYSTEM_PROMPT);
    }

    @Test
    @DisplayName("AI 호출이 실패하면 회의록을 실패 상태로 저장하고 빈 응답을 반환한다")
    void generate_aiFailure() {
        // given
        when(responseSpec.content()).thenThrow(new IllegalStateException("AI 호출 실패"));

        // when
        MinutesResponse response = minutesService.generate(MEETING_ID);

        // then
        assertThat(response.getContent()).isNull();

        ArgumentCaptor<Minutes> minutesCaptor = ArgumentCaptor.forClass(Minutes.class);
        verify(minutesRepository, times(2)).save(minutesCaptor.capture());
        Minutes saved = minutesCaptor.getAllValues().get(1);
        assertThat(saved.getStatus()).isEqualTo(MinutesStatus.FAILED);
        assertThat(saved.getFailedAt()).isNotNull();
        assertThat(saved.getContent()).isNull();
        assertThat(saved.getOneLineSummary()).isNull();
    }
}
