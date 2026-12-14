package sevendwarfs.minty.minty.minutes.service;

/** AI가 채워서 돌려줄 회의록 양식(TipTap JSON)입니다. */
public final class MinutesForm {

    public static final String JSON = """
            {"type":"doc","content":[
              {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"핵심 회의 요약"}]},
              {"type":"paragraph","content":[{"type":"text","text":"(요약)"}]},
              {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"회의 목적"}]},
              {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"(목적)"}]}]}]},
              {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"논의 내용"}]},
              {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"(논의)"}]}]}]},
              {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"주요 결정 사항"}]},
              {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"(결정)"}]}]}]},
              {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"추가 논의 필요 사항"}]},
              {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"(추가 논의)"}]}]}]},
              {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"실행 과제"}]},
              {"type":"table","content":[
                {"type":"tableRow","content":[
                  {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"과제 내용"}]}]},
                  {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"담당자"}]}]},
                  {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"기한"}]}]}
                ]},
                {"type":"tableRow","content":[
                  {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"(과제)"}]}]},
                  {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"(담당자)"}]}]},
                  {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"(기한)"}]}]}
                ]}
              ]},
              {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"다음 회의 일정"}]},
              {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"(일시와 주제)"}]}]}]}
            ]}
            """;

    private MinutesForm() {
    }
}
