package sevendwarfs.minty.minty.minutes.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.minutes.service.MinutesPdfBlock.Cell;
import sevendwarfs.minty.minty.minutes.service.MinutesPdfBlock.Item;
import sevendwarfs.minty.minty.minutes.service.MinutesPdfBlock.Kind;
import sevendwarfs.minty.minty.minutes.service.MinutesPdfBlock.Row;
import sevendwarfs.minty.minty.minutes.service.MinutesPdfBlock.Run;
import tools.jackson.databind.JsonNode;

/** 검증을 통과한 문서만 들어오므로 모르는 노드·표시는 버그로 보고 예외를 던진다. */
@Component
public class MinutesPdfBlockConverter {

    private static final int MAX_SPAN = 100;
    private static final int MAX_HEADING_LEVEL = 3;

    public List<MinutesPdfBlock> convert(JsonNode document) {
        if (document == null || !"doc".equals(document.path("type").asString(""))) {
            throw unsupported("doc");
        }
        return blocks(document.path("content"));
    }

    private List<MinutesPdfBlock> blocks(JsonNode nodes) {
        List<MinutesPdfBlock> result = new ArrayList<>();
        for (JsonNode node : nodes) {
            result.add(block(node));
        }
        return result;
    }

    private MinutesPdfBlock block(JsonNode node) {
        String type = node.path("type").asString("");
        return switch (type) {
            case "paragraph" -> new MinutesPdfBlock(Kind.PARAGRAPH, 0, 0, runs(node.path("content")), null, null, null);
            case "heading" -> new MinutesPdfBlock(Kind.HEADING, headingLevel(node), 0,
                    runs(node.path("content")), null, null, null);
            case "bulletList" -> new MinutesPdfBlock(Kind.BULLET_LIST, 0, 0, null, items(node, false), null, null);
            case "orderedList" -> new MinutesPdfBlock(Kind.ORDERED_LIST, 0, listStart(node), null,
                    items(node, false), null, null);
            case "taskList" -> new MinutesPdfBlock(Kind.TASK_LIST, 0, 0, null, items(node, true), null, null);
            case "blockquote" -> new MinutesPdfBlock(Kind.BLOCKQUOTE, 0, 0, null, null,
                    blocks(node.path("content")), null);
            case "horizontalRule" -> new MinutesPdfBlock(Kind.RULE, 0, 0, null, null, null, null);
            case "table" -> new MinutesPdfBlock(Kind.TABLE, 0, 0, null, null, null, rows(node));
            default -> throw unsupported(type);
        };
    }

    private List<Row> rows(JsonNode table) {
        List<Row> result = new ArrayList<>();
        for (JsonNode row : table.path("content")) {
            if (!"tableRow".equals(row.path("type").asString(""))) {
                throw unsupported(row.path("type").asString(""));
            }
            List<Cell> cells = new ArrayList<>();
            for (JsonNode cell : row.path("content")) {
                String type = cell.path("type").asString("");
                if (!"tableCell".equals(type) && !"tableHeader".equals(type)) {
                    throw unsupported(type);
                }
                cells.add(new Cell("tableHeader".equals(type), span(cell, "colspan"), span(cell, "rowspan"),
                        blocks(cell.path("content"))));
            }
            result.add(new Row(cells));
        }
        return result;
    }

    private int span(JsonNode cell, String name) {
        JsonNode value = cell.path("attrs").path(name);
        if (value.isMissingNode() || value.isNull()) {
            return 1;
        }
        if (!value.isIntegralNumber() || !value.canConvertToInt() || value.asInt() < 1 || value.asInt() > MAX_SPAN) {
            throw unsupported("tableCell");
        }
        return value.asInt();
    }

    private int headingLevel(JsonNode node) {
        int level = node.path("attrs").path("level").asInt(0);
        if (level < 1 || level > MAX_HEADING_LEVEL) {
            throw unsupported("heading");
        }
        return level;
    }

    private int listStart(JsonNode node) {
        JsonNode start = node.path("attrs").path("start");
        if (start.isMissingNode() || start.isNull()) {
            return 1;
        }
        if (!start.isIntegralNumber() || !start.canConvertToInt() || start.asInt() < 1) {
            throw unsupported("orderedList");
        }
        return start.asInt();
    }

    private List<Item> items(JsonNode list, boolean task) {
        String itemType = task ? "taskItem" : "listItem";
        List<Item> result = new ArrayList<>();
        for (JsonNode item : list.path("content")) {
            if (!itemType.equals(item.path("type").asString(""))) {
                throw unsupported(item.path("type").asString(""));
            }
            boolean checked = false;
            if (task) {
                JsonNode value = item.path("attrs").path("checked");
                if (!value.isBoolean()) {
                    throw unsupported("taskItem");
                }
                checked = value.asBoolean();
            }
            result.add(new Item(checked, blocks(item.path("content"))));
        }
        return result;
    }

    private List<Run> runs(JsonNode nodes) {
        List<Run> result = new ArrayList<>();
        for (JsonNode node : nodes) {
            String type = node.path("type").asString("");
            switch (type) {
                case "text" -> result.add(run(node, xmlSafe(node.path("text").asString("")), false));
                case "hardBreak" -> result.add(run(node, "", true));
                default -> throw unsupported(type);
            }
        }
        return result;
    }

    private Run run(JsonNode node, String text, boolean lineBreak) {
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strike = false;
        for (JsonNode mark : node.path("marks")) {
            String markType = mark.path("type").asString("");
            switch (markType) {
                case "bold" -> bold = true;
                case "italic" -> italic = true;
                case "underline" -> underline = true;
                case "strike" -> strike = true;
                case "highlight" -> { }
                case "comment" -> { }
                default -> throw unsupported(markType);
            }
        }
        return new Run(text, lineBreak, bold, italic, underline, strike);
    }

    /** XML 1.0에서 쓸 수 없는 제어 문자와 짝 없는 서로게이트는 PDF 변환(XML 파싱)을 깨므로 뺀다. */
    public static String xmlSafe(String text) {
        if (text == null) {
            return null;
        }
        StringBuilder result = new StringBuilder(text.length());
        text.codePoints().filter(MinutesPdfBlockConverter::isXmlChar).forEach(result::appendCodePoint);
        return result.toString();
    }

    private static boolean isXmlChar(int codePoint) {
        return codePoint == 0x9 || codePoint == 0xA || codePoint == 0xD
                || (codePoint >= 0x20 && codePoint <= 0xD7FF)
                || (codePoint >= 0xE000 && codePoint <= 0xFFFD)
                || (codePoint >= 0x10000 && codePoint <= 0x10FFFF);
    }

    private IllegalStateException unsupported(String type) {
        // 문서의 문자열을 메시지에 그대로 넣지 않는다(로그에 회의록 내용을 남기지 않기 위해).
        String safe = type != null && type.matches("[a-zA-Z]{1,40}") ? type : "unknown";
        return new IllegalStateException("PDF로 바꿀 수 없는 회의록 노드 또는 표시입니다: " + safe);
    }
}
