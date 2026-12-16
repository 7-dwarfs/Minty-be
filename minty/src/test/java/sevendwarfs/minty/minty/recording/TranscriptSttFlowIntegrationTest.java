package sevendwarfs.minty.minty.recording;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;
import sevendwarfs.minty.minty.recording.repository.RecordingMeetingAccessRepository;
import sevendwarfs.minty.minty.recording.repository.RecordingRepository;
import sevendwarfs.minty.minty.recording.repository.TranscriptRepository;
import sevendwarfs.minty.minty.recording.service.RecordingService;

/**
 * 가짜 STT(stt.client=fake, 기본값)로 실제 스케줄러가 끝난 녹음을 DONE까지 옮기는지 확인합니다.
 * 스케줄러는 10초 뒤부터 5초마다 돌므로 이 테스트는 최대 30초를 기다립니다.
 */
@SpringBootTest
@ActiveProfiles("test")
class TranscriptSttFlowIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @TempDir
    static Path storageDir;

    @DynamicPropertySource
    static void recordingStorage(DynamicPropertyRegistry registry) {
        registry.add("recording.storage-dir", () -> storageDir.toString());
    }

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RecordingMeetingAccessRepository meetingRepository;

    @Autowired
    private RecordingRepository recordingRepository;

    @Autowired
    private TranscriptRepository transcriptRepository;

    @Autowired
    private RecordingService recordingService;

    @Test
    @DisplayName("끝난 녹음은 PENDING → PROCESSING → DONE을 거쳐 구간 JSON이 저장되고, 빈 녹음은 바로 DONE([])이다")
    void endedRecordingsBecomeDone() throws Exception {
        // given
        Meeting meeting = saveMeeting(saveHost());
        Recording spoken = saveEndedRecording(meeting, "meeting-flow/spoken.webm", new byte[] {1, 2, 3});
        Recording empty = saveEndedRecording(meeting, "meeting-flow/empty.webm", new byte[0]);

        // when
        Transcript spokenTranscript = awaitDone(spoken.getId());
        Transcript emptyTranscript = awaitDone(empty.getId());

        // then
        assertThat(spokenTranscript.getContent()).startsWith("[{\"start\":0.0,\"end\":1.0,\"text\":");
        assertThat(spokenTranscript.getSttJobId()).isNotBlank();
        assertThat(emptyTranscript.getContent()).isEqualTo("[]");
        assertThat(emptyTranscript.getSttJobId()).isNull();
    }

    private Transcript awaitDone(Long recordingId) throws InterruptedException {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            Transcript transcript = transcriptRepository.findAll().stream()
                .filter(candidate -> candidate.getRecording().getId().equals(recordingId))
                .findFirst()
                .orElse(null);
            if (transcript != null && transcript.getStatus() == TranscriptStatus.DONE) {
                return transcript;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("전사가 DONE이 되지 않았습니다. recordingId=" + recordingId);
    }

    private Recording saveEndedRecording(Meeting meeting, String filePath, byte[] content) throws Exception {
        Path file = storageDir.resolve(filePath);
        Files.createDirectories(file.getParent());
        Files.write(file, content);
        Recording recording = recordingRepository.save(Recording.builder()
            .meeting(meeting)
            .filePath(filePath)
            .build());
        recordingService.markEnded(recording.getId());
        return recording;
    }

    private Member saveHost() {
        return memberRepository.save(Member.builder()
            .provider(AuthProvider.GITHUB)
            .providerId("transcript-test-" + System.nanoTime())
            .name("host-transcript")
            .email("transcript@example.com")
            .build());
    }

    private Meeting saveMeeting(Member host) {
        LocalDateTime startAt = LocalDateTime.now().plusMinutes(1);
        return meetingRepository.save(Meeting.builder()
            .host(host)
            .title("전사 테스트")
            .location("온라인")
            .maxParticipants(5)
            .startAt(startAt)
            .endAt(startAt.plusHours(1))
            .build());
    }
}
