package sevendwarfs.minty.minty.minutes.service;

import java.util.List;

public record MinutesPdfBlock(Kind kind, int level, int start, List<Run> runs, List<Item> items,
        List<MinutesPdfBlock> children, List<Row> rows) {

    public enum Kind {
        PARAGRAPH, HEADING, BULLET_LIST, ORDERED_LIST, TASK_LIST, BLOCKQUOTE, RULE, TABLE
    }

    /** 글 조각. cssClass는 코드가 고른 고정 문자열 조합이다(문서의 값이 아님). */
    public record Run(String text, boolean lineBreak, boolean bold, boolean italic, boolean underline,
            boolean strike) {

        public String cssClass() {
            StringBuilder classes = new StringBuilder();
            append(classes, bold, "b");
            append(classes, italic, "i");
            append(classes, underline, "u");
            append(classes, strike, "s");
            return classes.toString();
        }

        private static void append(StringBuilder classes, boolean on, String name) {
            if (on) {
                classes.append(classes.isEmpty() ? "" : " ").append(name);
            }
        }
    }

    public record Row(List<Cell> cells) {
    }

    public record Cell(boolean header, int colspan, int rowspan, List<MinutesPdfBlock> blocks) {
    }

    public record Item(boolean checked, List<MinutesPdfBlock> blocks) {
    }
}
