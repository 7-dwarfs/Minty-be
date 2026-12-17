package sevendwarfs.minty.minty.minutes.support;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** #72 e1a3b86 변환기 테스트의 일반 항목 예시와 표·서식을 가진 생성 문서. */
public final class GeneratedMinutesSamples {

    public static final String ITEMS = """
            {
              "summary": "핵심 요약입니다.",
              "purposes": ["목적 하나", "목적 둘"],
              "discussions": ["논의 하나", "논의 둘"],
              "decisions": ["결정 하나"],
              "openIssues": ["이슈 하나"],
              "actionItems": [
                {"task": "체크리스트 작성", "assignee": "담당자 A", "dueDate": "다음 주 화요일"},
                {"task": "문서 정리", "assignee": null, "dueDate": null}
              ],
              "nextMeetings": [
                {"schedule": "다음 주 금요일 오후 3시", "agenda": "배포 결과 점검"},
                {"schedule": null, "agenda": null}
              ]
            }
            """;

    public static final String DOC = """
            {"type":"doc","content":[
              {"type":"heading","attrs":{"level":2},"content":[
                {"type":"text","text":"실행 과제","marks":[{"type":"bold"}]}]},
              {"type":"table","content":[{"type":"tableRow","content":[
                {"type":"tableHeader","attrs":{"colspan":1,"rowspan":1,"colwidth":[160]},
                 "content":[{"type":"paragraph","content":[{"type":"text","text":"과제 내용"}]}]},
                {"type":"tableCell","attrs":{"colspan":2,"rowspan":1,"colwidth":null},
                 "content":[{"type":"paragraph","content":[
                   {"type":"text","text":"점검","marks":[{"type":"italic"},
                     {"type":"highlight","attrs":{"color":"teal"}}]},
                   {"type":"hardBreak"},{"type":"text","text":"다음 항목"}]}]}
              ]}]},
              {"type":"paragraph","content":[{"type":"text","text":"<b>일반 문자</b>",
                "marks":[{"type":"underline"},{"type":"strike"}]}]}
            ]}
            """;

    public static final String GENERATION_RESPONSE = """
            {
              "data": {
                "status": "COMPLETED",
                "content": {
                  "type": "doc",
                  "content": [
                    {
                      "type": "heading",
                      "attrs": {
                        "level": 2
                      },
                      "content": [
                        {
                          "type": "text",
                          "text": "핵심 회의 요약"
                        }
                      ]
                    },
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "자료 보관 절차를 점검하고 안내 문서 정비를 결정했다."
                        }
                      ]
                    },
                    {
                      "type": "heading",
                      "attrs": {
                        "level": 2
                      },
                      "content": [
                        {
                          "type": "text",
                          "text": "회의 목적"
                        }
                      ]
                    },
                    {
                      "type": "bulletList",
                      "content": [
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "자료 보관 절차 확인"
                                }
                              ]
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "heading",
                      "attrs": {
                        "level": 2
                      },
                      "content": [
                        {
                          "type": "text",
                          "text": "논의 내용"
                        }
                      ]
                    },
                    {
                      "type": "bulletList",
                      "content": [
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "분류 기준을 검토했다."
                                }
                              ]
                            }
                          ]
                        },
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "안내 문서의 예시를 보완한다."
                                }
                              ]
                            }
                          ]
                        },
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "추가 점검 범위를 확인했다."
                                }
                              ]
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "heading",
                      "attrs": {
                        "level": 2
                      },
                      "content": [
                        {
                          "type": "text",
                          "text": "주요 결정 사항"
                        }
                      ]
                    },
                    {
                      "type": "bulletList",
                      "content": [
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "분류 안내를 정비한다."
                                }
                              ]
                            }
                          ]
                        },
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "점검 결과를 공유한다."
                                }
                              ]
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "heading",
                      "attrs": {
                        "level": 2
                      },
                      "content": [
                        {
                          "type": "text",
                          "text": "추가 논의 필요 사항"
                        }
                      ]
                    },
                    {
                      "type": "bulletList",
                      "content": [
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "후속 점검 범위를 재확인한다."
                                }
                              ]
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "heading",
                      "attrs": {
                        "level": 2
                      },
                      "content": [
                        {
                          "type": "text",
                          "text": "실행 과제"
                        }
                      ]
                    },
                    {
                      "type": "table",
                      "content": [
                        {
                          "type": "tableRow",
                          "content": [
                            {
                              "type": "tableHeader",
                              "attrs": {
                                "colspan": 1,
                                "rowspan": 1,
                                "colwidth": null
                              },
                              "content": [
                                {
                                  "type": "paragraph",
                                  "content": [
                                    {
                                      "type": "text",
                                      "text": "과제 내용"
                                    }
                                  ]
                                }
                              ]
                            },
                            {
                              "type": "tableHeader",
                              "attrs": {
                                "colspan": 1,
                                "rowspan": 1,
                                "colwidth": null
                              },
                              "content": [
                                {
                                  "type": "paragraph",
                                  "content": [
                                    {
                                      "type": "text",
                                      "text": "담당자"
                                    }
                                  ]
                                }
                              ]
                            },
                            {
                              "type": "tableHeader",
                              "attrs": {
                                "colspan": 1,
                                "rowspan": 1,
                                "colwidth": null
                              },
                              "content": [
                                {
                                  "type": "paragraph",
                                  "content": [
                                    {
                                      "type": "text",
                                      "text": "기한"
                                    }
                                  ]
                                }
                              ]
                            }
                          ]
                        },
                        {
                          "type": "tableRow",
                          "content": [
                            {
                              "type": "tableCell",
                              "attrs": {
                                "colspan": 1,
                                "rowspan": 1,
                                "colwidth": null
                              },
                              "content": [
                                {
                                  "type": "paragraph",
                                  "content": [
                                    {
                                      "type": "text",
                                      "text": "안내 예시 정리"
                                    }
                                  ]
                                }
                              ]
                            },
                            {
                              "type": "tableCell",
                              "attrs": {
                                "colspan": 1,
                                "rowspan": 1,
                                "colwidth": null
                              },
                              "content": [
                                {
                                  "type": "paragraph",
                                  "content": [
                                    {
                                      "type": "text",
                                      "text": "담당자 A"
                                    }
                                  ]
                                }
                              ]
                            },
                            {
                              "type": "tableCell",
                              "attrs": {
                                "colspan": 1,
                                "rowspan": 1,
                                "colwidth": null
                              },
                              "content": [
                                {
                                  "type": "paragraph",
                                  "content": [
                                    {
                                      "type": "text",
                                      "text": "다음 점검 전"
                                    }
                                  ]
                                }
                              ]
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "heading",
                      "attrs": {
                        "level": 2
                      },
                      "content": [
                        {
                          "type": "text",
                          "text": "다음 회의 일정"
                        }
                      ]
                    },
                    {
                      "type": "bulletList",
                      "content": [
                        {
                          "type": "listItem",
                          "content": [
                            {
                              "type": "paragraph",
                              "content": [
                                {
                                  "type": "text",
                                  "text": "일시: 다음 정기 회의 / 안건: 정비 결과 확인"
                                }
                              ]
                            }
                          ]
                        }
                      ]
                    }
                  ]
                }
              },
              "message": "생성 결과 전달",
              "status": 200
            }
            """;

    private GeneratedMinutesSamples() {
    }

    public static JsonNode generationResponse(ObjectMapper mapper) throws IOException {
        return mapper.readTree(generationResponseJson());
    }

    public static String generationResponseJson() throws IOException {
        // 기능 패키지 밖 리소스를 추가하지 않는다. 격리 환경에서만 별도 예시를 읽기 전용으로 대입할 수 있다.
        String fixturePath = System.getenv("MINUTES_GENERATION_RESPONSE_FILE");
        return fixturePath == null || fixturePath.isBlank() ? GENERATION_RESPONSE
                : Files.readString(Path.of(fixturePath), StandardCharsets.UTF_8);
    }
}
