package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 전사 결과를 토대로 회의록을 생성하고 수정, 재시도 및 PDF 내보내기를 처리합니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinutesService {

    // Spring AI 2.1.0의 ResponseFormat은 스키마 이름을 지정하는 메서드가 없어 요청 시 이름은
    // "json_schema"로 고정됩니다. 스키마 내용은 MinutesForm.JSON_SCHEMA(논리 이름 minutes_items)를 씁니다.
    private static final OpenAiChatModel.ResponseFormat MINUTES_ITEMS_FORMAT =
            OpenAiChatModel.ResponseFormat.builder()
                    .type(OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA)
                    .jsonSchema(MinutesForm.JSON_SCHEMA)
                    .strict(true)
                    .build();

    private final MinutesRepository minutesRepository;
    private final ChatClient chatClient;
    private final JsonMapper jsonMapper;
    private final EntityManager entityManager;

    @Value("classpath:prompts/minutes-system.txt")
    private Resource systemPrompt;

    @Value("classpath:prompts/minutes-one-line.txt")
    private Resource oneLinePrompt;

    @Transactional(readOnly = true)
    public MinutesResponse findMinutes(long minutesId) {
        Minutes minutes = getMinutes(minutesId);
        String rawContent = minutes.getContent();
        JsonNode content = rawContent == null ? null : jsonMapper.readTree(rawContent);
        return MinutesResponse.of(content);
    }

    public MinutesResponse generate(long meetingId) {
        String transcriptText = findTranscriptText(meetingId);
        if (transcriptText.isBlank()) {
            throw new IllegalStateException("요약할 회의 내용이 없습니다. meetingId=" + meetingId);
        }

        Minutes minutes = minutesRepository.findByMeetingId(meetingId)
                .orElseGet(() -> Minutes.builder()
                        .meeting(entityManager.getReference(Meeting.class, meetingId))
                        .build());
        if (minutes.getStatus() == MinutesStatus.FAILED) {
            minutes.retryGeneration();
        }
        minutes.startProcessing();
        minutes = minutesRepository.save(minutes);

        JsonNode result = null;
        try {
            JsonNode aiResult = jsonMapper.readTree(askJson(read(systemPrompt), transcriptText));
            // TODO(#72): validateMinutes(aiResult)로 AI가 돌려준 항목 JSON을 검증합니다.
            // TODO(#72): convertToTiptap(aiResult)로 검증된 항목을 TipTap 문서로 바꿉니다.
            String content = jsonMapper.writeValueAsString(aiResult);
            // TODO(#72): 변환이 끝나면 저장할 content를 convertToTiptap(aiResult)의 결과로 바꿉니다.
            String oneLine = ask(read(oneLinePrompt), transcriptText);
            minutes.completeGeneration(content, oneLine.substring(0, Math.min(oneLine.length(), 255)));
            result = aiResult;
        } catch (Exception e) {
            log.warn("회의록 생성 실패. meetingId={}", meetingId, e);
            minutes.failGeneration(LocalDateTime.now());
        }
        minutesRepository.save(minutes);
        return MinutesResponse.of(result);
    }

    // TODO(#72): AI가 돌려준 항목 JSON이 MinutesForm.JSON_SCHEMA와 항목별 계약을 지키는지 검증합니다.
    private void validateMinutes(JsonNode aiResult) {
        // TODO(#72): JSON Schema 검증과 항목별 계약 검사를 구현합니다.
    }

    private JsonNode convertToTiptap(JsonNode aiResult) {
        // TODO(#72): 검증된 항목 JSON을 회의록 본문인 TipTap 문서로 변환합니다.
        throw new UnsupportedOperationException("Tiptap 변환은 아직 구현되지 않았습니다.");
    }

    // TODO(#72): recording 도메인에 조회 서비스가 생기면 그 서비스로 바꿉니다.
    private String findTranscriptText(long meetingId) {
        List<String> contents = entityManager.createQuery("""
                        select s.content from TranscriptSegment s
                        where s.transcript.recording.meeting.id = :meetingId
                          and s.transcript.status = sevendwarfs.minty.minty.recording.entity.TranscriptStatus.DONE
                        order by s.transcript.recording.id, s.startMs
                        """, String.class)
                .setParameter("meetingId", meetingId)
                .getResultList();
        return String.join("\n", contents);
    }

    private String askJson(String system, String user) {
        OpenAiChatOptions.Builder options = OpenAiChatOptions.builder();
        options.responseFormat(MINUTES_ITEMS_FORMAT);
        return chatClient.prompt().options(options).system(system).user(user).call().content()
                .strip()
                .replaceAll("^```(json)?\\s*|\\s*```$", "");
    }

    private String ask(String system, String user) {
        return chatClient.prompt().system(system).user(user).call().content()
                .strip()
                .replaceAll("^```(json)?\\s*|\\s*```$", "");
    }

    private String read(Resource resource) {
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Minutes getMinutes(long minutesId) {
        return minutesRepository.findById(minutesId)
                .orElseThrow(() -> new IllegalArgumentException("회의록을 찾을 수 없습니다. minutesId=" + minutesId));
    }
}
