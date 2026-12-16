package sevendwarfs.minty.minty.minutes.service;

import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * #72의 일반 항목 계약을 검증하고 같은 형태의 Tiptap 문서로 변환합니다.
 * #72 통합 시 MinutesTiptapConverter와 이 변환을 한 곳으로 모읍니다.
 */
@Component
@RequiredArgsConstructor
public class MinutesGeneratedItemsConverter {

    private static final Set<String> FIELDS = Set.of("summary", "purposes", "discussions", "decisions",
            "openIssues", "actionItems", "nextMeetings");

    private static final String KEY_TYPE = "type";
    private static final String KEY_TEXT = "text";
    private static final String KEY_ATTRS = "attrs";
    private static final String KEY_CONTENT = "content";
    private static final String KEY_LEVEL = "level";
    private static final String KEY_COLSPAN = "colspan";
    private static final String KEY_ROWSPAN = "rowspan";
    private static final String KEY_COLWIDTH = "colwidth";

    private static final String TYPE_DOC = "doc";
    private static final String TYPE_HEADING = "heading";
    private static final String TYPE_PARAGRAPH = "paragraph";
    private static final String TYPE_TEXT = "text";
    private static final String TYPE_HARD_BREAK = "hardBreak";
    private static final String TYPE_BULLET_LIST = "bulletList";
    private static final String TYPE_LIST_ITEM = "listItem";
    private static final String TYPE_TABLE = "table";
    private static final String TYPE_TABLE_ROW = "tableRow";
    private static final String TYPE_TABLE_HEADER = "tableHeader";
    private static final String TYPE_TABLE_CELL = "tableCell";

    private static final String FIELD_SUMMARY = "summary";
    private static final String FIELD_PURPOSES = "purposes";
    private static final String FIELD_DISCUSSIONS = "discussions";
    private static final String FIELD_DECISIONS = "decisions";
    private static final String FIELD_OPEN_ISSUES = "openIssues";
    private static final String FIELD_ACTION_ITEMS = "actionItems";
    private static final String FIELD_NEXT_MEETINGS = "nextMeetings";
    private static final String FIELD_TASK = "task";
    private static final String FIELD_ASSIGNEE = "assignee";
    private static final String FIELD_DUE_DATE = "dueDate";
    private static final String FIELD_SCHEDULE = "schedule";
    private static final String FIELD_AGENDA = "agenda";

    private static final String TITLE_SUMMARY = "핵심 회의 요약";
    private static final String TITLE_PURPOSES = "회의 목적";
    private static final String TITLE_DISCUSSIONS = "논의 내용";
    private static final String TITLE_DECISIONS = "주요 결정 사항";
    private static final String TITLE_OPEN_ISSUES = "추가 논의 필요 사항";
    private static final String TITLE_ACTION_ITEMS = "실행 과제";
    private static final String TITLE_NEXT_MEETINGS = "다음 회의 일정";
    private static final String TABLE_HEADER_TASK = "과제 내용";
    private static final String TABLE_HEADER_ASSIGNEE = "담당자";
    private static final String TABLE_HEADER_DUE_DATE = "기한";

    private static final String PLACEHOLDER_NONE = "해당 없음";
    private static final String PLACEHOLDER_UNDECIDED = "미정";
    private static final String SCHEDULE_PREFIX = "일시: ";
    private static final String AGENDA_PREFIX = " / 안건: ";
    private static final int HEADING_LEVEL = 2;
    private static final int DEFAULT_CELL_SPAN = 1;
    private static final String LINE_BREAK_PATTERN = "\\r\\n|\\r|\\n";

    private final ObjectMapper jsonMapper;

    /**
     * 검증된 회의록 항목 JSON을 TipTap 문서 JSON으로 변환합니다.
     *
     * <p>#72 MinutesForm.JSON_SCHEMA의 필수 키·자료형·추가 키 금지를 검사합니다.
     * 문자열은 일반 텍스트로만 다루고 Markdown이나 HTML을 해석하지 않습니다. 입력 노드는 바꾸지 않습니다.
     */
    public JsonNode convertToTiptap(JsonNode aiResult) {
        validateItems(aiResult);

        ArrayNode content = jsonMapper.createArrayNode();
        content.add(createHeading(TITLE_SUMMARY));
        content.add(createParagraph(plainText(aiResult, FIELD_SUMMARY)));
        content.add(createHeading(TITLE_PURPOSES));
        content.add(createBulletList(aiResult.get(FIELD_PURPOSES)));
        content.add(createHeading(TITLE_DISCUSSIONS));
        content.add(createBulletList(aiResult.get(FIELD_DISCUSSIONS)));
        content.add(createHeading(TITLE_DECISIONS));
        content.add(createBulletList(aiResult.get(FIELD_DECISIONS)));
        content.add(createHeading(TITLE_OPEN_ISSUES));
        content.add(createBulletList(aiResult.get(FIELD_OPEN_ISSUES)));
        content.add(createHeading(TITLE_ACTION_ITEMS));
        content.add(createActionItemsTable(aiResult.get(FIELD_ACTION_ITEMS)));
        content.add(createHeading(TITLE_NEXT_MEETINGS));
        content.add(createNextMeetingsList(aiResult.get(FIELD_NEXT_MEETINGS)));

        ObjectNode document = jsonMapper.createObjectNode();
        document.put(KEY_TYPE, TYPE_DOC);
        document.set(KEY_CONTENT, content);
        return document;
    }

    private void validateItems(JsonNode body) {
        requireFields(body, FIELDS);
        requireText(body.get(FIELD_SUMMARY), false);
        for (String field : Set.of(FIELD_PURPOSES, FIELD_DISCUSSIONS, FIELD_DECISIONS, FIELD_OPEN_ISSUES)) {
            requireArray(body.get(field));
            for (JsonNode value : body.get(field)) {
                requireText(value, false);
            }
        }
        requireArray(body.get(FIELD_ACTION_ITEMS));
        for (JsonNode item : body.get(FIELD_ACTION_ITEMS)) {
            requireFields(item, Set.of(FIELD_TASK, FIELD_ASSIGNEE, FIELD_DUE_DATE));
            requireText(item.get(FIELD_TASK), false);
            requireText(item.get(FIELD_ASSIGNEE), true);
            requireText(item.get(FIELD_DUE_DATE), true);
        }
        requireArray(body.get(FIELD_NEXT_MEETINGS));
        for (JsonNode item : body.get(FIELD_NEXT_MEETINGS)) {
            requireFields(item, Set.of(FIELD_SCHEDULE, FIELD_AGENDA));
            requireText(item.get(FIELD_SCHEDULE), true);
            requireText(item.get(FIELD_AGENDA), true);
        }
    }

    private void requireFields(JsonNode node, Set<String> fields) {
        if (node == null || !node.isObject() || node.size() != fields.size()
                || !node.propertyNames().containsAll(fields)) {
            invalid();
        }
    }

    private void requireText(JsonNode node, boolean nullable) {
        if (node == null || !(node.isString() || nullable && node.isNull())) {
            invalid();
        }
    }

    private void requireArray(JsonNode node) {
        if (node == null || !node.isArray()) {
            invalid();
        }
    }

    private void invalid() {
        throw new MinutesException(MinutesErrorCode.INVALID_MINUTES_CONTENT, "doc");
    }

    private ObjectNode createHeading(String title) {
        ObjectNode heading = jsonMapper.createObjectNode();
        heading.put(KEY_TYPE, TYPE_HEADING);
        ObjectNode attrs = jsonMapper.createObjectNode();
        attrs.put(KEY_LEVEL, HEADING_LEVEL);
        heading.set(KEY_ATTRS, attrs);
        ArrayNode content = jsonMapper.createArrayNode();
        content.add(createText(title));
        heading.set(KEY_CONTENT, content);
        return heading;
    }

    private ObjectNode createParagraph(String text) {
        ObjectNode paragraph = jsonMapper.createObjectNode();
        paragraph.put(KEY_TYPE, TYPE_PARAGRAPH);
        paragraph.set(KEY_CONTENT, createInlineContent(text));
        return paragraph;
    }

    private ArrayNode createInlineContent(String text) {
        ArrayNode content = jsonMapper.createArrayNode();
        String[] lines = text.split(LINE_BREAK_PATTERN, -1);
        for (int i = 0; i < lines.length; i++) {
            if (!lines[i].isEmpty()) {
                content.add(createText(lines[i]));
            }
            if (i < lines.length - 1) {
                content.add(createHardBreak());
            }
        }
        return content;
    }

    private ObjectNode createText(String text) {
        ObjectNode textNode = jsonMapper.createObjectNode();
        textNode.put(KEY_TYPE, TYPE_TEXT);
        textNode.put(KEY_TEXT, text);
        return textNode;
    }

    private ObjectNode createHardBreak() {
        ObjectNode hardBreak = jsonMapper.createObjectNode();
        hardBreak.put(KEY_TYPE, TYPE_HARD_BREAK);
        return hardBreak;
    }

    private JsonNode createBulletList(JsonNode items) {
        if (items == null || !items.isArray() || items.size() == 0) {
            return createParagraph(PLACEHOLDER_NONE);
        }
        ObjectNode bulletList = jsonMapper.createObjectNode();
        bulletList.put(KEY_TYPE, TYPE_BULLET_LIST);
        ArrayNode content = jsonMapper.createArrayNode();
        for (JsonNode item : items) {
            content.add(createListItem(plainText(item)));
        }
        bulletList.set(KEY_CONTENT, content);
        return bulletList;
    }

    private ObjectNode createListItem(String text) {
        ObjectNode listItem = jsonMapper.createObjectNode();
        listItem.put(KEY_TYPE, TYPE_LIST_ITEM);
        ArrayNode content = jsonMapper.createArrayNode();
        content.add(createParagraph(text));
        listItem.set(KEY_CONTENT, content);
        return listItem;
    }

    private JsonNode createActionItemsTable(JsonNode actionItems) {
        if (actionItems == null || !actionItems.isArray() || actionItems.size() == 0) {
            return createParagraph(PLACEHOLDER_NONE);
        }
        ArrayNode rows = jsonMapper.createArrayNode();
        rows.add(createTableRow(
                createTableCell(TYPE_TABLE_HEADER, TABLE_HEADER_TASK),
                createTableCell(TYPE_TABLE_HEADER, TABLE_HEADER_ASSIGNEE),
                createTableCell(TYPE_TABLE_HEADER, TABLE_HEADER_DUE_DATE)));
        for (JsonNode item : actionItems) {
            rows.add(createTableRow(
                    createTableCell(TYPE_TABLE_CELL, plainText(item, FIELD_TASK)),
                    createTableCell(TYPE_TABLE_CELL, plainTextOrUndecided(item, FIELD_ASSIGNEE)),
                    createTableCell(TYPE_TABLE_CELL, plainTextOrUndecided(item, FIELD_DUE_DATE))));
        }
        ObjectNode table = jsonMapper.createObjectNode();
        table.put(KEY_TYPE, TYPE_TABLE);
        table.set(KEY_CONTENT, rows);
        return table;
    }

    private ObjectNode createTableRow(ObjectNode... cells) {
        ObjectNode row = jsonMapper.createObjectNode();
        row.put(KEY_TYPE, TYPE_TABLE_ROW);
        ArrayNode content = jsonMapper.createArrayNode();
        for (ObjectNode cell : cells) {
            content.add(cell);
        }
        row.set(KEY_CONTENT, content);
        return row;
    }

    private ObjectNode createTableCell(String type, String text) {
        ObjectNode cell = jsonMapper.createObjectNode();
        cell.put(KEY_TYPE, type);
        ObjectNode attrs = jsonMapper.createObjectNode();
        attrs.put(KEY_COLSPAN, DEFAULT_CELL_SPAN);
        attrs.put(KEY_ROWSPAN, DEFAULT_CELL_SPAN);
        attrs.putNull(KEY_COLWIDTH);
        cell.set(KEY_ATTRS, attrs);
        ArrayNode content = jsonMapper.createArrayNode();
        content.add(createParagraph(text));
        cell.set(KEY_CONTENT, content);
        return cell;
    }

    private JsonNode createNextMeetingsList(JsonNode nextMeetings) {
        if (nextMeetings == null || !nextMeetings.isArray() || nextMeetings.size() == 0) {
            return createParagraph(PLACEHOLDER_NONE);
        }
        ObjectNode bulletList = jsonMapper.createObjectNode();
        bulletList.put(KEY_TYPE, TYPE_BULLET_LIST);
        ArrayNode content = jsonMapper.createArrayNode();
        for (JsonNode meeting : nextMeetings) {
            String text = SCHEDULE_PREFIX + plainTextOrUndecided(meeting, FIELD_SCHEDULE)
                    + AGENDA_PREFIX + plainTextOrUndecided(meeting, FIELD_AGENDA);
            content.add(createListItem(text));
        }
        bulletList.set(KEY_CONTENT, content);
        return bulletList;
    }

    private String plainText(JsonNode parent, String field) {
        return plainText(parent.get(field));
    }

    private String plainText(JsonNode value) {
        return value == null || value.isNull() ? "" : value.asString();
    }

    private String plainTextOrUndecided(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        return value == null || value.isNull() ? PLACEHOLDER_UNDECIDED : value.asString();
    }
}
