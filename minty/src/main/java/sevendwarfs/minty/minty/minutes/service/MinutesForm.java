package sevendwarfs.minty.minty.minutes.service;

/**
 * AI가 채워서 돌려줄 회의록 항목 JSON Schema입니다.
 *
 * <p>OpenAI Structured Outputs(strict)가 지원하는 JSON Schema 일부만 사용합니다. 주석을 넣을 수 없는
 * JSON이므로 각 필드의 의미는 {@code description}에 적었습니다. 모든 object는 모든 필드를
 * {@code required}로 두고 {@code additionalProperties}를 {@code false}로 막아, 정해진 항목 밖의
 * 값이 섞이지 않게 합니다.
 *
 * <ul>
 *   <li>{@code summary}: 핵심 회의 요약(문자열)</li>
 *   <li>{@code purposes}: 회의 목적 목록(문자열 배열, 정보가 없으면 빈 배열)</li>
 *   <li>{@code discussions}: 논의 내용 목록(문자열 배열, 정보가 없으면 빈 배열)</li>
 *   <li>{@code decisions}: 주요 결정 사항 목록(문자열 배열, 정보가 없으면 빈 배열)</li>
 *   <li>{@code openIssues}: 추가 논의 필요 사항 목록(문자열 배열, 정보가 없으면 빈 배열)</li>
 *   <li>{@code actionItems}: 실행 과제 목록. 각 항목은 과제({@code task}), 담당자
 *       ({@code assignee}), 기한({@code dueDate})을 가집니다. 담당자와 기한은 없으면
 *       {@code null}입니다. 기한은 발언 원문을 유지하고 추론하지 않습니다.</li>
 *   <li>{@code nextMeetings}: 다음 회의 일정 목록. 각 항목은 일시({@code schedule})와 안건
 *       ({@code agenda})을 가집니다. 각 값이 없으면 {@code null}입니다. 일시는 발언 원문을 유지하고
 *       추론하지 않습니다.</li>
 * </ul>
 */
public final class MinutesForm {

    public static final String JSON_SCHEMA = """
            {
              "type": "object",
              "description": "전사 자료에서 추출한 회의록 항목입니다. 모든 문자열은 Tiptap이나 Markdown이 아닌 일반 텍스트입니다.",
              "properties": {
                "summary": {
                  "type": "string",
                  "description": "회의 전체를 한두 문장으로 정리한 핵심 회의 요약입니다. 발언에 없는 내용은 추측하지 않습니다."
                },
                "purposes": {
                  "type": "array",
                  "description": "회의 목적 목록입니다. 정보가 없으면 빈 배열([])입니다.",
                  "items": {
                    "type": "string"
                  }
                },
                "discussions": {
                  "type": "array",
                  "description": "논의 내용 목록입니다. 정보가 없으면 빈 배열([])입니다.",
                  "items": {
                    "type": "string"
                  }
                },
                "decisions": {
                  "type": "array",
                  "description": "확정된 주요 결정 사항 목록입니다. 정보가 없으면 빈 배열([])입니다.",
                  "items": {
                    "type": "string"
                  }
                },
                "openIssues": {
                  "type": "array",
                  "description": "추가 논의가 필요한 사항 목록입니다. 정보가 없으면 빈 배열([])입니다.",
                  "items": {
                    "type": "string"
                  }
                },
                "actionItems": {
                  "type": "array",
                  "description": "실행 과제 목록입니다. 정보가 없으면 빈 배열([])입니다.",
                  "items": {
                    "type": "object",
                    "description": "회의에서 정한 실행 과제 하나입니다.",
                    "properties": {
                      "task": {
                        "type": "string",
                        "description": "실행할 과제 내용입니다."
                      },
                      "assignee": {
                        "type": ["string", "null"],
                        "description": "과제 담당자입니다. 발언에 담당자가 없으면 null입니다."
                      },
                      "dueDate": {
                        "type": ["string", "null"],
                        "description": "과제 기한입니다. 발언에 나온 기한 표현을 원문 그대로 유지하고 날짜를 추론하지 않습니다. 기한이 없으면 null입니다."
                      }
                    },
                    "required": ["task", "assignee", "dueDate"],
                    "additionalProperties": false
                  }
                },
                "nextMeetings": {
                  "type": "array",
                  "description": "다음 회의 일정 목록입니다. 정보가 없으면 빈 배열([])입니다.",
                  "items": {
                    "type": "object",
                    "description": "다음 회의 일정 하나입니다.",
                    "properties": {
                      "schedule": {
                        "type": ["string", "null"],
                        "description": "다음 회의 일시입니다. 발언에 나온 일시 표현을 원문 그대로 유지하고 날짜를 추론하지 않습니다. 일시가 없으면 null입니다."
                      },
                      "agenda": {
                        "type": ["string", "null"],
                        "description": "다음 회의 안건입니다. 안건이 없으면 null입니다."
                      }
                    },
                    "required": ["schedule", "agenda"],
                    "additionalProperties": false
                  }
                }
              },
              "required": ["summary", "purposes", "discussions", "decisions", "openIssues", "actionItems",
                "nextMeetings"],
              "additionalProperties": false
            }
            """;

    private MinutesForm() {
    }
}
