package sevendwarfs.minty.minty.minutes.support;

/**
 * 회의록 문서 검사와 PDF 변환 테스트에서 쓰는 예시 문서입니다.
 */
public final class MinutesSamples {

    /** 프론트엔드와 함께 쓰는 예시 ProseMirror 문서입니다. */
    public static final String DOCUMENT_JSON = """
        {
          "type": "doc",
          "content": [
            { "type": "heading", "attrs": { "level": 1 }, "content": [{ "type": "text", "text": "회의록 문서 예시" }] },
            { "type": "heading", "attrs": { "level": 2 }, "content": [{ "type": "text", "text": "핵심 요약" }] },
            { "type": "paragraph", "content": [
              { "type": "text", "text": "굵게", "marks": [{ "type": "bold" }] },
              { "type": "text", "text": " 기울임", "marks": [{ "type": "italic" }] },
              { "type": "text", "text": " 밑줄", "marks": [{ "type": "underline" }] },
              { "type": "text", "text": " 취소선", "marks": [{ "type": "strike" }] },
              { "type": "text", "text": " 주황", "marks": [{ "type": "highlight", "attrs": { "color": "orange" } }] },
              { "type": "text", "text": " 파랑", "marks": [{ "type": "highlight", "attrs": { "color": "blue" } }] },
              { "type": "text", "text": " 청록", "marks": [{ "type": "highlight", "attrs": { "color": "teal" } }] },
              { "type": "text", "text": " 의견이 연결된 글", "marks": [{ "type": "comment", "attrs": {\
         "commentId": "11111111-1111-4111-8111-111111111111" } }] }
            ] },
            { "type": "paragraph" },
            { "type": "heading", "attrs": { "level": 3 }, "content": [{ "type": "text", "text": "목록과 실행 과제" }] },
            { "type": "bulletList", "content": [
              { "type": "listItem", "content": [{ "type": "paragraph", "content": [{ "type": "text",\
         "text": "글머리 목록" }] }] }
            ] },
            { "type": "orderedList", "attrs": { "start": 3 }, "content": [
              { "type": "listItem", "content": [{ "type": "paragraph", "content": [{ "type": "text",\
         "text": "세 번째 결정" }] }] },
              { "type": "listItem", "content": [{ "type": "paragraph", "content": [{ "type": "text",\
         "text": "네 번째 결정" }] }] }
            ] },
            { "type": "taskList", "content": [
              { "type": "taskItem", "attrs": { "checked": true }, "content": [{ "type": "paragraph",\
         "content": [{ "type": "text", "text": "완료한 과제 — 홍길동" }] }] },
              { "type": "taskItem", "attrs": { "checked": false }, "content": [{ "type": "paragraph",\
         "content": [{ "type": "text", "text": "진행할 과제 — 김철수 · 기한 12월 20일" }] }] }
            ] },
            { "type": "blockquote", "content": [{ "type": "paragraph", "content": [
              { "type": "text", "text": "회의 중 인용한 내용" },
              { "type": "hardBreak" },
              { "type": "text", "text": "줄바꿈 뒤 이어지는 내용" }
            ] }] },
            { "type": "horizontalRule" }
          ]
        }
        """;

    private MinutesSamples() {
    }
}
