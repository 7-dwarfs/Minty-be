package sevendwarfs.minty.minty.recording.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 녹음 하나를 텍스트로 바꾼(STT) 결과입니다. transcripts 테이블.
 * 녹음 하나에 하나만 있고, 변환이 끝나면(DONE) 회의 전문을 content에 한 덩어리로 저장합니다.
 * - sttJobId는 기존 비동기 워커의 작업 번호이며 동기 변환에서는 사용하지 않습니다.
 * - failedAt은 마지막으로 실패한 시각이며 FAILED일 때만 있습니다. retryCount는 다시 시도한 횟수입니다.
 * 상태 사이의 규칙은 DB CHECK 제약에 있습니다. 상태를 바꾸는 메서드는 관련 컬럼을 한 번에 바꿔 제약을 지킵니다.
 * 워커 응답과 상태의 대응은 stt-worker/API.md의 "Spring 상태와의 대응"을 따릅니다.
 */
@Entity
@Table(name = "transcripts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_transcripts_recording", columnNames = "recording_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transcript {

    // 워커 실패·작업 분실 때 다시 보내는 상한이다. 처음 1번 + 다시 시도 3번까지 보내고, 그다음 실패는 FAILED로 끝낸다.
    public static final int MAX_RETRY_COUNT = 3;

    // 워커 결과의 빈 segments와 같은 모양이다. 말소리가 없었다는 뜻이며 실패가 아니다.
    private static final String NO_SPEECH_CONTENT = "[]";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recording_id", nullable = false)
    private Recording recording;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TranscriptStatus status;

    // 변환이 끝나기 전이나 실패하면 NULL이다.
    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @Column(length = 64)
    private String sttJobId;

    private LocalDateTime failedAt;

    @Column(nullable = false)
    private Integer retryCount;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 회의가 끝나 변환을 기다릴 때 만든다. 상태는 PENDING, 다시 시도한 횟수는 0으로 시작한다.
    @Builder
    private Transcript(Recording recording) {
        this.recording = recording;
        this.status = TranscriptStatus.PENDING;
        this.retryCount = 0;
    }

    // 워커가 작업을 받았다. 이 작업 번호로 결과를 조회한다.
    public void startProcessing(String sttJobId) {
        validateStatus(TranscriptStatus.PENDING);
        if (sttJobId == null || sttJobId.isBlank()) {
            throw new IllegalArgumentException("STT 워커 작업 번호가 필요합니다.");
        }
        this.sttJobId = sttJobId;
        this.status = TranscriptStatus.PROCESSING;
    }

    public void startSynchronousProcessing() {
        validateStatus(TranscriptStatus.PENDING);
        this.sttJobId = null;
        this.status = TranscriptStatus.PROCESSING;
    }

    // 워커가 변환을 끝냈다. content는 구간 JSON([{start,end,text}])이며, 말소리가 없으면 "[]"이다.
    public void complete(String content) {
        validateStatus(TranscriptStatus.PROCESSING);
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("변환을 완료하려면 전사 내용이 필요합니다.");
        }
        this.content = content;
        this.status = TranscriptStatus.DONE;
    }

    // 녹음 파일이 비어 있으면(입장권만 받고 조각 없이 끝남) 워커에 보내지 않고 말소리 없음으로 끝낸다.
    public void completeWithoutSpeech() {
        validateStatus(TranscriptStatus.PENDING);
        this.content = NO_SPEECH_CONTENT;
        this.status = TranscriptStatus.DONE;
    }

    /*
     * 워커가 실패(failed)했거나 작업을 잃어버렸다(404). 상한 전이면 다시 보낼 수 있게 PENDING으로 되돌리고,
     * 상한에 닿았으면 FAILED로 끝낸다. 워커가 꺼져 있는 경우(연결 실패)는 이 메서드를 부르지 않는다.
     */
    public void failAttempt(LocalDateTime failedAt) {
        validateStatus(TranscriptStatus.PROCESSING);
        if (retryCount < MAX_RETRY_COUNT) {
            this.retryCount = retryCount + 1;
            this.sttJobId = null;
            this.status = TranscriptStatus.PENDING;
            return;
        }
        fail(failedAt);
    }

    // 다시 보내도 소용없는 실패(녹음 파일이 없음)는 횟수와 상관없이 바로 FAILED로 끝낸다.
    public void fail(LocalDateTime failedAt) {
        if (status != TranscriptStatus.PENDING && status != TranscriptStatus.PROCESSING) {
            throw new IllegalStateException("전사 상태가 PENDING이나 PROCESSING이어야 합니다. 현재 상태=" + status);
        }
        if (failedAt == null) {
            throw new IllegalArgumentException("전사 실패 시각이 필요합니다.");
        }
        this.sttJobId = null;
        this.failedAt = failedAt;
        this.status = TranscriptStatus.FAILED;
    }

    // 호스트가 다시 변환을 요청했다. 처음 만든 상태로 되돌려 다시 시도 횟수도 새로 센다.
    public void retryTranscription() {
        validateStatus(TranscriptStatus.FAILED);
        this.failedAt = null;
        this.retryCount = 0;
        this.sttJobId = null;
        this.status = TranscriptStatus.PENDING;
    }

    private void validateStatus(TranscriptStatus expectedStatus) {
        if (status != expectedStatus) {
            throw new IllegalStateException("전사 상태가 " + expectedStatus + "이어야 합니다. 현재 상태=" + status);
        }
    }
}
