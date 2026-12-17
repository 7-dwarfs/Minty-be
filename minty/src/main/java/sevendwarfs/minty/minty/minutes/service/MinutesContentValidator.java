package sevendwarfs.minty.minty.minutes.service;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@Component
@RequiredArgsConstructor
public class MinutesContentValidator {

    private static final int MAX_SPAN = 100;
    private static final Set<String> BLOCKS = Set.of("paragraph", "heading", "bulletList", "orderedList",
            "taskList", "blockquote", "horizontalRule", "table");
    private static final Set<String> CELLS = Set.of("tableHeader", "tableCell");
    private static final Set<String> INLINE = Set.of("text", "hardBreak");
    private static final Set<String> SIMPLE_MARKS = Set.of("bold", "italic", "strike", "underline");
    private static final Set<String> COLORS = Set.of("orange", "blue", "teal");
    private static final Map<String, Set<String>> ATTRS = Map.of(
            "heading", Set.of("level"), "orderedList", Set.of("start", "type"),
            "taskItem", Set.of("checked"), "highlight", Set.of("color"), "comment", Set.of("commentId"),
            "tableHeader", Set.of("colspan", "rowspan", "colwidth"),
            "tableCell", Set.of("colspan", "rowspan", "colwidth"));
    private final ObjectMapper objectMapper;

    public Set<String> validate(JsonNode document) {
        if (document == null || !document.isObject() || !"doc".equals(document.path("type").asString(""))) {
            invalid("doc");
        }
        Set<String> anchors = new HashSet<>();
        visit(document, null, 1, new int[]{0}, anchors);
        if (objectMapper.writeValueAsString(document).getBytes(StandardCharsets.UTF_8).length > 512 * 1024) {
            invalid("doc");
        }
        return Set.copyOf(anchors);
    }

    public String quotedText(JsonNode document, String anchorId) {
        StringBuilder text = new StringBuilder();
        collectText(document, document, anchorId, text, new QuoteState());
        String value = text.toString();
        if (value.length() <= 500) {
            return value;
        }
        int end = Character.isHighSurrogate(value.charAt(498)) ? 498 : 499;
        return value.substring(0, end) + "…";
    }

    public JsonNode withoutCommentMarks(JsonNode document, Set<String> anchorIds) {
        if (anchorIds.isEmpty()) {
            return document;
        }
        JsonNode copy = document.deepCopy();
        removeMarks(copy, anchorIds);
        return copy;
    }

    public JsonNode withMergedText(JsonNode document) {
        JsonNode copy = document.deepCopy();
        mergeText(copy);
        return copy;
    }

    private void mergeText(JsonNode node) {
        if (!(node.path("content") instanceof ArrayNode children)) {
            return;
        }
        ArrayNode merged = objectMapper.createArrayNode();
        for (JsonNode child : children) {
            JsonNode last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last instanceof ObjectNode previous && "text".equals(previous.path("type").asString(""))
                    && "text".equals(child.path("type").asString(""))
                    && previous.path("marks").equals(child.path("marks"))) {
                previous.put("text", previous.path("text").asString("") + child.path("text").asString(""));
                continue;
            }
            mergeText(child);
            merged.add(child);
        }
        ((ObjectNode) node).set("content", merged);
    }

    private void removeMarks(JsonNode node, Set<String> anchorIds) {
        if (node.has("marks") && node.path("marks").isArray() && node instanceof ObjectNode object) {
            ArrayNode kept = objectMapper.createArrayNode();
            for (JsonNode mark : node.path("marks")) {
                boolean removed = "comment".equals(mark.path("type").asString(""))
                        && anchorIds.contains(mark.path("attrs").path("commentId").asString("").toLowerCase());
                if (!removed) {
                    kept.add(mark);
                }
            }
            if (kept.isEmpty()) {
                object.remove("marks");
            } else {
                object.set("marks", kept);
            }
        }
        node.path("content").forEach(child -> removeMarks(child, anchorIds));
    }

    private void collectText(JsonNode node, JsonNode block, String anchorId, StringBuilder text, QuoteState state) {
        String type = node.path("type").asString("");
        if ("hardBreak".equals(type) && !text.isEmpty() && state.block == block) {
            state.separate = true;
        }
        if ("text".equals(type)) {
            for (JsonNode mark : node.path("marks")) {
                if ("comment".equals(mark.path("type").asString(""))
                        && anchorId.equalsIgnoreCase(mark.path("attrs").path("commentId").asString(""))) {
                    if (!text.isEmpty() && (state.separate || state.block != block)) {
                        text.append(' ');
                    }
                    text.append(node.path("text").asString(""));
                    state.block = block;
                    state.separate = false;
                    break;
                }
            }
        }
        for (JsonNode child : node.path("content")) {
            collectText(child, node, anchorId, text, state);
        }
    }

    private static final class QuoteState {
        private JsonNode block;
        private boolean separate;
    }

    private void visit(JsonNode node, String parent, int depth, int[] count, Set<String> anchors) {
        if (depth > 20 || ++count[0] > 5000 || !node.isObject() || !node.path("type").isString()) {
            invalid("doc");
        }
        String type = node.path("type").asString("");
        Set<String> allowed = parent == null ? Set.of("doc") : switch (parent) {
            case "paragraph", "heading" -> INLINE;
            case "bulletList", "orderedList" -> Set.of("listItem");
            case "taskList" -> Set.of("taskItem");
            case "table" -> Set.of("tableRow");
            case "tableRow" -> CELLS;
            case "doc", "blockquote", "listItem", "taskItem", "tableHeader", "tableCell" -> BLOCKS;
            default -> Set.of();
        };
        if (!allowed.contains(type)) {
            invalid(safeType(type));
        }
        Set<String> fields = "text".equals(type) ? Set.of("type", "text", "marks")
                : "hardBreak".equals(type) ? Set.of("type", "marks")
                : Set.of("type", "content", "attrs");
        checkFields(node, fields, type);
        checkAttrs(node, type);
        if ("text".equals(type) && (!node.path("text").isString()
                || node.path("text").asString("").isEmpty() || node.path("text").asString("").length() > 10000)) {
            invalid(type);
        }
        if (node.has("marks")) {
            if (!node.path("marks").isArray()) {
                invalid(type);
            }
            for (JsonNode mark : node.path("marks")) {
                checkMark(mark, anchors);
            }
        }
        JsonNode children = node.path("content");
        if (node.has("content") && !children.isArray()) {
            invalid(type);
        }
        boolean required = Set.of("doc", "bulletList", "orderedList", "taskList",
                "blockquote", "listItem", "taskItem", "table", "tableRow", "tableHeader", "tableCell").contains(type);
        if (required && children.isEmpty()) {
            invalid(type);
        }
        if (Set.of("text", "hardBreak", "horizontalRule").contains(type) && !children.isEmpty()) {
            invalid(type);
        }
        if (Set.of("listItem", "taskItem").contains(type)
                && !"paragraph".equals(children.path(0).path("type").asString(""))) {
            invalid(type);
        }
        for (JsonNode child : children) {
            visit(child, type, depth + 1, count, anchors);
        }
    }

    private void checkMark(JsonNode mark, Set<String> anchors) {
        String type = mark.path("type").asString("");
        if (!mark.isObject() || !(SIMPLE_MARKS.contains(type) || Set.of("highlight", "comment").contains(type))) {
            invalid(safeType(type));
        }
        checkFields(mark, Set.of("type", "attrs"), type);
        checkAttrs(mark, type);
        if ("comment".equals(type)) {
            String anchor = mark.path("attrs").path("commentId").asString("");
            try {
                if (!UUID.fromString(anchor).toString().equalsIgnoreCase(anchor)) {
                    invalid(type);
                }
            } catch (IllegalArgumentException exception) {
                invalid(type);
            }
            anchors.add(UUID.fromString(anchor).toString());
        }
    }

    private void checkAttrs(JsonNode node, String type) {
        JsonNode attrs = node.path("attrs");
        if (node.has("attrs")) {
            if (!attrs.isObject()) {
                invalid(type);
            }
            checkFields(attrs, ATTRS.getOrDefault(type, Set.of()), type);
        }
        switch (type) {
            case "heading" -> {
                if (!integerAtLeast(attrs.path("level"), 1) || attrs.path("level").asInt() > 3) {
                    invalid(type);
                }
            }
            case "orderedList" -> {
                if (attrs.has("start") && !integerAtLeast(attrs.path("start"), 1)) {
                    invalid(type);
                }
                if (attrs.has("type") && !attrs.path("type").isNull()) {
                    invalid(type);
                }
            }
            case "taskItem" -> {
                if (!attrs.path("checked").isBoolean()) {
                    invalid(type);
                }
            }
            case "highlight" -> {
                if (!attrs.path("color").isString() || !COLORS.contains(attrs.path("color").asString(""))) {
                    invalid(type);
                }
            }
            case "comment" -> {
                if (!attrs.path("commentId").isString()) {
                    invalid(type);
                }
            }
            case "tableHeader", "tableCell" -> checkCellAttrs(attrs, type);
            default -> { }
        }
    }

    private void checkCellAttrs(JsonNode attrs, String type) {
        for (String span : Set.of("colspan", "rowspan")) {
            if (attrs.has(span) && (!integerAtLeast(attrs.path(span), 1) || attrs.path(span).asInt() > MAX_SPAN)) {
                invalid(type);
            }
        }
        JsonNode widths = attrs.path("colwidth");
        if (attrs.has("colwidth") && !widths.isNull()) {
            if (!widths.isArray()) {
                invalid(type);
            }
            for (JsonNode width : widths) {
                if (!integerAtLeast(width, 1)) {
                    invalid(type);
                }
            }
        }
    }

    private boolean integerAtLeast(JsonNode value, int minimum) {
        return value.isIntegralNumber() && value.canConvertToInt() && value.asInt() >= minimum;
    }

    private void checkFields(JsonNode node, Set<String> allowed, String type) {
        for (String field : node.propertyNames()) {
            if (!allowed.contains(field)) {
                invalid(type);
            }
        }
    }

    private String safeType(String type) {
        return type != null && type.matches("[a-zA-Z]{1,40}") ? type : "doc";
    }

    private void invalid(String type) {
        throw new MinutesException(MinutesErrorCode.INVALID_MINUTES_CONTENT, type);
    }
}
