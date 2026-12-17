package sevendwarfs.minty.minty.recording.service;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.CloseStatus;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.common.websocket.support.WebSocketMessageSender;
import sevendwarfs.minty.minty.recording.dto.RecordingStreamErrorResponseDTO;
import sevendwarfs.minty.minty.recording.dto.RecordingStreamStartRequestDTO;
import sevendwarfs.minty.minty.recording.dto.RecordingStreamStartedResponseDTO;
import sevendwarfs.minty.minty.recording.type.RecordingMessageType;
import sevendwarfs.minty.minty.recording.type.RecordingStreamError;

/**
 * 녹음 WebSocket 연결 하나를 녹음 파일 하나로 받습니다.
 * START(입장권) → STARTED → 바이너리 조각을 파일 끝에 이어 쓰기 → 연결이 닫히면(정상이든 끊김이든) 파일을 닫고 ended_at 기록.
 * 끊긴 연결을 이어 받지 않습니다. 클라이언트가 다시 시작하면 새 입장권, 새 녹음, 새 파일이 됩니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecordingStreamService {

    public static final String DOMAIN = "RECORDING";

    private final RecordingTicketStore ticketStore;
    private final RecordingFileStorage fileStorage;
    private final RecordingService recordingService;
    private final TranscriptSubmissionService transcriptSubmissionService;
    private final WebSocketMessageSender messageSender;
    private final WebSocketMessageCodec codec;

    // WebSocket 연결 ID → 받고 있는 녹음. 연결 하나에 녹음 하나만 있다.
    private final Map<String, OpenRecording> openRecordings = new ConcurrentHashMap<>();

    public void start(ClientSession sender, String requestId, RecordingStreamStartRequestDTO request)
        throws IOException {
        if (openRecordings.containsKey(sender.getSessionId())) {
            send(sender, RecordingMessageType.ERROR, requestId,
                RecordingStreamErrorResponseDTO.of(RecordingStreamError.ALREADY_STARTED));
            return;
        }

        String ticketValue = request == null ? null : request.getTicket();
        Optional<RecordingTicket> consumed = ticketStore.consume(ticketValue);
        if (consumed.isEmpty()) {
            reject(sender, requestId, RecordingStreamError.INVALID_TICKET, CloseStatus.POLICY_VIOLATION);
            return;
        }

        RecordingTicket ticket = consumed.get();
        if (ticket.isExpired(ticketStore.now()) || !sender.authenticate(ticket.memberId())) {
            recordingService.markEnded(ticket.recordingId());
            reject(sender, requestId, RecordingStreamError.INVALID_TICKET, CloseStatus.POLICY_VIOLATION);
            return;
        }

        if (!sender.assignBinaryDomain(DOMAIN)) {
            recordingService.markEnded(ticket.recordingId());
            reject(sender, requestId, RecordingStreamError.ALREADY_STARTED, CloseStatus.POLICY_VIOLATION);
            return;
        }

        RecordingFileWriter writer;
        try {
            writer = fileStorage.openNew(ticket.filePath());
        } catch (IOException exception) {
            log.warn("Failed to open recording file. recordingId={}", ticket.recordingId(), exception);
            recordingService.markEnded(ticket.recordingId());
            reject(sender, requestId, RecordingStreamError.STORAGE_FAILED, CloseStatus.SERVER_ERROR);
            return;
        }

        openRecordings.put(sender.getSessionId(),
            new OpenRecording(ticket.recordingId(), ticket.meetingId(), sender, writer));

        // START를 처리하는 사이에 연결이 이미 끊겼다면 onDisconnect가 이 녹음을 못 봤으므로 여기서 닫는다.
        if (!sender.isOpen()) {
            finish(sender);
            return;
        }

        send(sender, RecordingMessageType.STARTED, requestId,
            new RecordingStreamStartedResponseDTO(ticket.recordingId()));
        log.info("Recording stream started. meetingId={}, recordingId={}", ticket.meetingId(), ticket.recordingId());
    }

    // 조각 내용은 해석하지 않고 받은 순서대로 붙인다. 음성은 로그에 남기지 않는다.
    public void append(ClientSession sender, ByteBuffer payload) throws IOException {
        OpenRecording recording = openRecordings.get(sender.getSessionId());
        if (recording == null) {
            sender.getWebsocketSession().close(CloseStatus.NOT_ACCEPTABLE);
            return;
        }

        try {
            recording.writer().append(payload);
        } catch (IOException exception) {
            // 디스크가 가득 차는 등 더 쓸 수 없으면 연결을 닫는다. 닫히면 finish가 그때까지의 파일을 마무리한다.
            log.warn("Failed to append recording chunk. recordingId={}", recording.recordingId(), exception);
            sender.getWebsocketSession().close(CloseStatus.SERVER_ERROR);
        }
    }

    // 정상 종료(1000)와 끊김(1006 등)을 같게 처리한다. 둘 다 그때까지 받은 파일이 하나의 녹음이 된다.
    public void finish(ClientSession session) {
        OpenRecording recording = openRecordings.remove(session.getSessionId());
        if (recording == null) {
            return;
        }

        try {
            recording.writer().close();
        } catch (IOException exception) {
            log.warn("Failed to close recording file. recordingId={}", recording.recordingId(), exception);
        }
        recordingService.markEnded(recording.recordingId());
        transcriptSubmissionService.submitRecording(recording.recordingId());
        log.info("Recording stream ended. meetingId={}, recordingId={}, chunks={}, bytes={}",
            recording.meetingId(), recording.recordingId(),
            recording.writer().getChunkCount(), recording.writer().getBytesWritten());
    }

    /*
     * 회의가 끝나면 그 회의의 열린 녹음 연결을 정상 종료(1000)로 닫는다.
     * 닫힌 연결은 onDisconnect → finish로 파일과 ended_at이 정리된다.
     * 회의 종료 처리(meeting 패키지)에서 불러야 한다.
     */
    public void closeMeetingRecordings(Long meetingId) {
        List<OpenRecording> targets = openRecordings.values().stream()
            .filter(recording -> recording.meetingId().equals(meetingId))
            .toList();

        for (OpenRecording recording : targets) {
            try {
                recording.session().getWebsocketSession().close(CloseStatus.NORMAL);
            } catch (IOException exception) {
                log.warn("Failed to close recording connection. recordingId={}", recording.recordingId(), exception);
                finish(recording.session());
            }
        }
    }

    public boolean isRecording(Long meetingId) {
        return openRecordings.values().stream()
            .anyMatch(recording -> recording.meetingId().equals(meetingId));
    }

    // 서버가 정상적으로 꺼질 때 열린 파일을 닫고 ended_at을 남긴다.
    @PreDestroy
    public void finishAll() {
        List<OpenRecording> remaining = List.copyOf(openRecordings.values());
        for (OpenRecording recording : remaining) {
            finish(recording.session());
        }
    }

    private void reject(ClientSession sender, String requestId, RecordingStreamError error, CloseStatus closeStatus)
        throws IOException {
        send(sender, RecordingMessageType.ERROR, requestId, RecordingStreamErrorResponseDTO.of(error));
        sender.getWebsocketSession().close(closeStatus);
    }

    private void send(ClientSession target, RecordingMessageType type, String requestId, Object payload)
        throws IOException {
        messageSender.send(target,
            new WebsocketEnvelope(DOMAIN, type.name(), requestId, codec.convertToPayload(payload)));
    }

    private record OpenRecording(Long recordingId, Long meetingId, ClientSession session, RecordingFileWriter writer) {
    }
}
