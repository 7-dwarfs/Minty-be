package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.integration.MinutesAiClient;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MinutesServiceTest {

    private static final long MEETING_ID = 1L;
    private static final long MINUTES_ID = 99L;
    private static final String TRANSCRIPT = "회의 전사 내용";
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
    private static final String TIPTAP_DOCUMENT_JSON = """
            {
              "type": "doc",
              "content": [
                {
                  "type": "heading",
                  "attrs": {"level": 2},
                  "content": [{"type": "text", "text": "핵심 회의 요약"}]
                },
                {
                  "type": "paragraph",
                  "content": [{"type": "text", "text": "회의에서 다음 일정을 정했습니다."}]
                }
              ]
            }
            """;

    private final MinutesRepository minutesRepository = mock(MinutesRepository.class);
    private final MinutesAiClient minutesAiClient = mock(MinutesAiClient.class);
    private final MinutesTiptapConverter minutesTiptapConverter = mock(MinutesTiptapConverter.class);
    private final JsonMapper jsonMapper = JsonMapper.shared();
    private final EntityManager entityManager = mock(EntityManager.class);
    private final MinutesService minutesService = new MinutesService(
            minutesRepository, minutesAiClient, minutesTiptapConverter, jsonMapper, entityManager);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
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
    @DisplayName("AI 항목 JSON을 Tiptap 문서로 변환해 저장하고 같은 문서를 반환한다")
    void generate_savesTiptapDocument() {
        // given
        JsonNode aiResult = jsonMapper.readTree(ITEMS_JSON);
        JsonNode document = jsonMapper.readTree(TIPTAP_DOCUMENT_JSON);
        when(minutesAiClient.generateMinutes(TRANSCRIPT)).thenReturn(aiResult);
        when(minutesTiptapConverter.convertToTiptap(aiResult)).thenReturn(document);
        when(minutesAiClient.generateOneLineSummary(TRANSCRIPT)).thenReturn(ONE_LINE);

        // when
        MinutesResponse response = minutesService.generate(MEETING_ID);

        // then
        assertThat(response.getContent()).isSameAs(document);

        ArgumentCaptor<Minutes> minutesCaptor = ArgumentCaptor.forClass(Minutes.class);
        verify(minutesRepository, times(2)).save(minutesCaptor.capture());
        Minutes saved = minutesCaptor.getAllValues().get(1);
        assertThat(saved.getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(saved.getOneLineSummary()).isEqualTo(ONE_LINE);
        assertThat(jsonMapper.readTree(saved.getContent())).isEqualTo(document);
        verify(minutesTiptapConverter).convertToTiptap(aiResult);
    }

    @Test
    @DisplayName("AI 호출이 실패하면 회의록을 실패 상태로 저장하고 빈 응답을 반환한다")
    void generate_aiFailure() {
        // given
        when(minutesAiClient.generateMinutes(TRANSCRIPT))
                .thenThrow(new IllegalStateException("AI 호출 실패"));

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
        verify(minutesTiptapConverter, never()).convertToTiptap(any());
    }

    @Test
    @DisplayName("Tiptap 변환이 실패하면 회의록을 실패 상태로 저장하고 빈 응답을 반환한다")
    void generate_conversionFailure() {
        // given
        JsonNode aiResult = jsonMapper.readTree(ITEMS_JSON);
        when(minutesAiClient.generateMinutes(TRANSCRIPT)).thenReturn(aiResult);
        when(minutesTiptapConverter.convertToTiptap(aiResult))
                .thenThrow(new IllegalArgumentException("변환 실패"));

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
        verify(minutesAiClient, never()).generateOneLineSummary(anyString());
    }

    @Test
    @DisplayName("회의 ID로 저장된 Tiptap 문서를 조회하면 회의록 ID가 달라도 같은 문서를 반환한다")
    void findMinutes_roundTripsTiptapDocument() {
        // given
        JsonNode document = jsonMapper.readTree(TIPTAP_DOCUMENT_JSON);
        Minutes minutes = Minutes.builder().meeting(mock(Meeting.class)).build();
        ReflectionTestUtils.setField(minutes, "id", MINUTES_ID);
        minutes.startProcessing();
        minutes.completeGeneration(jsonMapper.writeValueAsString(document), ONE_LINE);
        when(minutesRepository.findByMeetingId(MEETING_ID)).thenReturn(Optional.of(minutes));

        // when
        MinutesResponse response = minutesService.findMinutes(MEETING_ID);

        // then
        assertThat(response.getContent()).isEqualTo(document);
        verify(minutesRepository).findByMeetingId(MEETING_ID);
        verify(minutesRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("회의 ID에 해당하는 회의록이 없으면 IllegalArgumentException이 난다")
    void findMinutes_notFound() {
        // given
        long missingMeetingId = 999L;
        when(minutesRepository.findByMeetingId(missingMeetingId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> minutesService.findMinutes(missingMeetingId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("meetingId=" + missingMeetingId);
    }
}
