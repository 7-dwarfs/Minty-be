package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.minutes.dto.MinutesResponse;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.integration.MinutesAiClient;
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

    private final MinutesRepository minutesRepository;
    private final MinutesAiClient minutesAiClient;
    private final MinutesTiptapConverter minutesTiptapConverter;
    private final JsonMapper jsonMapper;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public MinutesResponse findMinutes(long meetingId) {
        Minutes minutes = getMinutes(meetingId);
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
            JsonNode aiResult = minutesAiClient.generateMinutes(transcriptText);
            // TODO(#72): converter 호출 전에 validateMinutes(aiResult)로 AI 응답을 검증합니다.
            JsonNode document = minutesTiptapConverter.convertToTiptap(aiResult);
            String content = jsonMapper.writeValueAsString(document);
            String oneLine = minutesAiClient.generateOneLineSummary(transcriptText);
            minutes.completeGeneration(content, oneLine.substring(0, Math.min(oneLine.length(), 255)));
            result = document;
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

    private Minutes getMinutes(long meetingId) {
        return minutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new IllegalArgumentException("회의록을 찾을 수 없습니다. meetingId=" + meetingId));
    }
}
