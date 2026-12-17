package sevendwarfs.minty.minty.recording.integration;

import java.util.List;

/**
 * 작업 조회 결과입니다. segments는 DONE일 때만 있고, 말소리가 없으면 빈 목록입니다.
 */
public record SttJobResult(SttJobStatus status, List<SttSegment> segments) {

    public static SttJobResult of(SttJobStatus status) {
        return new SttJobResult(status, null);
    }

    public static SttJobResult done(List<SttSegment> segments) {
        return new SttJobResult(SttJobStatus.DONE, List.copyOf(segments));
    }
}
