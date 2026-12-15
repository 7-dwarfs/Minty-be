package sevendwarfs.minty.minty.minutes.integration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.minutes.service.MinutesForm;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 회의 전사 텍스트로 회의록 항목과 한 줄 요약을 생성하는 Spring AI 호출을 담당합니다.
 */
@Component
@RequiredArgsConstructor
public class MinutesAiClient {

    // Spring AI 2.1.0의 ResponseFormat은 스키마 이름을 지정하는 메서드가 없어 요청 시 이름은
    // "json_schema"로 고정됩니다. 스키마 내용은 MinutesForm.JSON_SCHEMA(논리 이름 minutes_items)를 씁니다.
    private static final OpenAiChatModel.ResponseFormat MINUTES_ITEMS_FORMAT =
            OpenAiChatModel.ResponseFormat.builder()
                    .type(OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA)
                    .jsonSchema(MinutesForm.JSON_SCHEMA)
                    .strict(true)
                    .build();

    private static final String CODE_FENCE_PATTERN = "^```(json)?\\s*|\\s*```$";

    private final ChatClient chatClient;
    private final JsonMapper jsonMapper;

    @Value("classpath:prompts/minutes-system.txt")
    private Resource systemPrompt;

    @Value("classpath:prompts/minutes-one-line.txt")
    private Resource oneLinePrompt;

    public JsonNode generateMinutes(String transcriptText) {
        String content = askJson(read(systemPrompt), transcriptText);
        return jsonMapper.readTree(content);
    }

    public String generateOneLineSummary(String transcriptText) {
        return ask(read(oneLinePrompt), transcriptText);
    }

    private String askJson(String system, String user) {
        OpenAiChatOptions.Builder options = OpenAiChatOptions.builder();
        options.responseFormat(MINUTES_ITEMS_FORMAT);
        return chatClient.prompt().options(options).system(system).user(user).call().content()
                .strip()
                .replaceAll(CODE_FENCE_PATTERN, "");
    }

    private String ask(String system, String user) {
        return chatClient.prompt().system(system).user(user).call().content()
                .strip()
                .replaceAll(CODE_FENCE_PATTERN, "");
    }

    private String read(Resource resource) {
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
