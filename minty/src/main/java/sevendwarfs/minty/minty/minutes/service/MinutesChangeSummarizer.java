package sevendwarfs.minty.minty.minutes.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

public final class MinutesChangeSummarizer {

    public static final String FALLBACK = "문서 내용 수정";
    private static final String NO_SECTION = "본문";

    private MinutesChangeSummarizer() {
    }

    public static String summarize(JsonNode before, JsonNode after) {
        List<Block> oldBlocks = blocks(before, false);
        List<Block> newBlocks = blocks(after, false);
        if (oldBlocks.equals(newBlocks)) {
            return FALLBACK;
        }
        if (blocks(before, true).equals(blocks(after, true))) {
            return "하이라이트 변경";
        }
        Map<String, List<List<String>>> sections = new LinkedHashMap<>();
        newBlocks.forEach(block -> pair(sections, block.section()).get(1).add(block.canon()));
        oldBlocks.forEach(block -> pair(sections, block.section()).get(0).add(block.canon()));
        List<String> phrases = new ArrayList<>();
        sections.forEach((section, pair) -> {
            List<String> removed = new ArrayList<>(pair.get(0));
            List<String> added = new ArrayList<>(pair.get(1));
            pair.get(1).forEach(removed::remove);
            pair.get(0).forEach(added::remove);
            int modified = Math.min(removed.size(), added.size());
            addPhrase(phrases, section, added.size() - modified, "추가");
            addPhrase(phrases, section, modified, "수정");
            addPhrase(phrases, section, removed.size() - modified, "삭제");
        });
        return phrases.isEmpty() ? FALLBACK : String.join(", ", phrases);
    }

    private static List<List<String>> pair(Map<String, List<List<String>>> sections, String section) {
        return sections.computeIfAbsent(section, key -> List.of(new ArrayList<>(), new ArrayList<>()));
    }

    private static void addPhrase(List<String> phrases, String section, int count, String action) {
        if (count > 0) {
            phrases.add(section + " " + count + "건 " + action);
        }
    }

    private static List<Block> blocks(JsonNode document, boolean dropHighlight) {
        List<Block> blocks = new ArrayList<>();
        String section = NO_SECTION;
        for (JsonNode block : document.path("content")) {
            if ("heading".equals(block.path("type").asString(""))) {
                section = plainText(block);
                continue;
            }
            if ("table".equals(block.path("type").asString(""))) {
                for (JsonNode row : block.path("content")) {
                    blocks.add(new Block(section, canon(row, dropHighlight)));
                }
                continue;
            }
            blocks.add(new Block(section, canon(block, dropHighlight)));
        }
        return blocks;
    }

    private static String plainText(JsonNode node) {
        StringBuilder text = new StringBuilder();
        collect(node, text);
        return text.isEmpty() ? NO_SECTION : text.toString();
    }

    private static void collect(JsonNode node, StringBuilder text) {
        if ("text".equals(node.path("type").asString(""))) {
            text.append(node.path("text").asString(""));
        }
        node.path("content").forEach(child -> collect(child, text));
    }

    private static String canon(JsonNode node, boolean dropHighlight) {
        StringBuilder out = new StringBuilder(node.path("type").asString("")).append(node.path("attrs"));
        StringBuilder run = new StringBuilder();
        String runMarks = null;
        out.append('[');
        for (JsonNode child : node.path("content")) {
            if ("text".equals(child.path("type").asString(""))) {
                String marks = marks(child, dropHighlight);
                if (runMarks != null && !runMarks.equals(marks)) {
                    out.append("t{").append(runMarks).append('}').append(run).append(';');
                    run.setLength(0);
                }
                runMarks = marks;
                run.append(child.path("text").asString(""));
                continue;
            }
            if (runMarks != null) {
                out.append("t{").append(runMarks).append('}').append(run).append(';');
                run.setLength(0);
                runMarks = null;
            }
            out.append(canon(child, dropHighlight)).append(';');
        }
        if (runMarks != null) {
            out.append("t{").append(runMarks).append('}').append(run).append(';');
        }
        return out.append(']').toString();
    }

    private static String marks(JsonNode text, boolean dropHighlight) {
        List<String> marks = new ArrayList<>();
        for (JsonNode mark : text.path("marks")) {
            String type = mark.path("type").asString("");
            if (!"comment".equals(type) && !(dropHighlight && "highlight".equals(type))) {
                marks.add(type + mark.path("attrs"));
            }
        }
        marks.sort(null);
        return String.join(",", marks);
    }

    private record Block(String section, String canon) {
    }
}
