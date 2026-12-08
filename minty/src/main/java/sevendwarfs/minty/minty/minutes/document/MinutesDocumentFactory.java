package sevendwarfs.minty.minty.minutes.document;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@Component
@RequiredArgsConstructor
public class MinutesDocumentFactory {

    private static final int HEADING_LEVEL = 2;
    private static final int LIST_START = 1;
    private static final DateTimeFormatter DUE_DATE_FORMAT = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private final ObjectMapper objectMapper;

    public String create(String summary, List<String> decisions, List<ActionItem> actionItems) {
        ObjectNode document = objectMapper.createObjectNode();
        document.put("type", "doc");
        ArrayNode blocks = document.putArray("content");

        addHeading(blocks, "핵심 요약");
        List<String> paragraphs = summary == null ? List.of()
                : summary.lines().filter(line -> !line.isBlank()).toList();
        if (paragraphs.isEmpty()) {
            addParagraph(blocks, null);
        } else {
            paragraphs.forEach(paragraph -> addParagraph(blocks, paragraph));
        }

        addHeading(blocks, "주요 결정 사항");
        if (decisions == null || decisions.isEmpty()) {
            // 빈 목록은 편집기 스키마에 맞지 않으므로 입력할 수 있는 문단으로 둔다.
            addParagraph(blocks, null);
        } else {
            ObjectNode orderedList = blocks.addObject().put("type", "orderedList");
            orderedList.putObject("attrs").put("start", LIST_START);
            ArrayNode items = orderedList.putArray("content");
            for (String decision : decisions) {
                ObjectNode item = items.addObject().put("type", "listItem");
                addParagraph(item.putArray("content"), decision);
            }
        }

        addHeading(blocks, "실행 과제");
        if (actionItems == null || actionItems.isEmpty()) {
            addParagraph(blocks, null);
        } else {
            ArrayNode tasks = blocks.addObject().put("type", "taskList").putArray("content");
            for (ActionItem actionItem : actionItems) {
                ObjectNode task = tasks.addObject().put("type", "taskItem");
                task.putObject("attrs").put("checked", false);
                addParagraph(task.putArray("content"), formatActionItem(actionItem));
            }
        }
        return objectMapper.writeValueAsString(document);
    }

    private void addHeading(ArrayNode blocks, String title) {
        ObjectNode heading = blocks.addObject().put("type", "heading");
        heading.putObject("attrs").put("level", HEADING_LEVEL);
        addText(heading.putArray("content"), title);
    }

    private void addParagraph(ArrayNode blocks, String text) {
        ObjectNode paragraph = blocks.addObject().put("type", "paragraph");
        if (text != null && !text.isEmpty()) {
            addText(paragraph.putArray("content"), text);
        }
    }

    private void addText(ArrayNode content, String text) {
        content.addObject().put("type", "text").put("text", text);
    }

    private String formatActionItem(ActionItem actionItem) {
        StringBuilder text = new StringBuilder(actionItem.getContent());
        boolean hasAssignee = actionItem.getAssigneeName() != null && !actionItem.getAssigneeName().isBlank();
        if (hasAssignee) {
            text.append(" — ").append(actionItem.getAssigneeName());
        }
        if (actionItem.getDueDate() != null) {
            text.append(hasAssignee ? " · " : " — ");
            text.append("기한 ").append(DUE_DATE_FORMAT.format(actionItem.getDueDate()));
        }
        return text.toString();
    }

    @Getter
    @AllArgsConstructor
    public static class ActionItem {

        private final String content;
        private final String assigneeName;
        private final LocalDate dueDate;
    }
}

