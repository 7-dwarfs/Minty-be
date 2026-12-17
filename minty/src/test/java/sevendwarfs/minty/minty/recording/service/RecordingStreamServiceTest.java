package sevendwarfs.minty.minty.recording.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import sevendwarfs.minty.minty.common.websocket.codec.WebSocketMessageCodec;
import sevendwarfs.minty.minty.common.websocket.message.WebsocketEnvelope;
import sevendwarfs.minty.minty.common.websocket.session.ClientSession;
import sevendwarfs.minty.minty.common.websocket.support.WebSocketMessageSender;
import sevendwarfs.minty.minty.recording.dto.RecordingStreamErrorResponseDTO;
import sevendwarfs.minty.minty.recording.dto.RecordingStreamStartRequestDTO;
import sevendwarfs.minty.minty.recording.dto.RecordingStreamStartedResponseDTO;
import sevendwarfs.minty.minty.recording.type.RecordingStreamError;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecordingStreamServiceTest {

    private static final Long RECORDING_ID = 100L;
    private static final Long MEETING_ID = 12L;
    private static final Long HOST_ID = 1L;
    private static final String REQUEST_ID = "request-1";
    private static final String FILE_PATH = "meeting-12/test.webm";
    private static final int CHUNK_SIZE = 4_000;

    @TempDir
    Path storageDir;

    private final RecordingTicketStore ticketStore = new RecordingTicketStore();
    private final RecordingService recordingService = mock(RecordingService.class);
    private final TranscriptSubmissionService submissionService = mock(TranscriptSubmissionService.class);
    private final WebSocketMessageSender messageSender = mock(WebSocketMessageSender.class);
    private final WebSocketMessageCodec codec = new WebSocketMessageCodec(JsonMapper.builder().build());

    private RecordingStreamService streamService() {
        return new RecordingStreamService(ticketStore, new RecordingFileStorage(storageDir.toString()),
            recordingService, submissionService, messageSender, codec);
    }

    @Test
    @DisplayName("START 후 보낸 조각을 순서대로 이어 쓴 파일은 원본과 바이트가 같고, 닫히면 ended_at을 기록한다")
    void start_append_finish() throws IOException {
        // given
        RecordingStreamService service = streamService();
        ClientSession session = clientSession("session-1");
        byte[] original = randomBytes(CHUNK_SIZE * 5 + 123);
        String ticket = issueTicket();

        // when
        service.start(session, REQUEST_ID, startRequest(ticket));
        for (int offset = 0; offset < original.length; offset += CHUNK_SIZE) {
            int end = Math.min(offset + CHUNK_SIZE, original.length);
            service.append(session, ByteBuffer.wrap(Arrays.copyOfRange(original, offset, end)));
        }
        service.finish(session);

        // then
        assertThat(sentEnvelope().type()).isEqualTo("STARTED");
        assertThat(sentEnvelope().payload())
            .isEqualTo(codec.convertToPayload(new RecordingStreamStartedResponseDTO(RECORDING_ID)));
        assertThat(session.getBinaryDomain()).isEqualTo(RecordingStreamService.DOMAIN);
        assertThat(Files.readAllBytes(storageDir.resolve(FILE_PATH))).isEqualTo(original);
        verify(recordingService).markEnded(RECORDING_ID);
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(recordingService, submissionService);
        order.verify(recordingService).markEnded(RECORDING_ID);
        order.verify(submissionService).submitRecording(RECORDING_ID);
    }

    @Test
    @DisplayName("중간에 끊겨도 그때까지 받은 조각이 파일로 남고 ended_at을 기록한다")
    void finish_afterAbnormalClose() throws IOException {
        // given
        RecordingStreamService service = streamService();
        ClientSession session = clientSession("session-1");
        byte[] firstChunk = randomBytes(CHUNK_SIZE);
        service.start(session, REQUEST_ID, startRequest(issueTicket()));
        service.append(session, ByteBuffer.wrap(firstChunk));

        // when: 1006처럼 끊기면 공통 핸들러가 onDisconnect → finish를 부른다
        service.finish(session);
        service.finish(session);

        // then
        assertThat(Files.readAllBytes(storageDir.resolve(FILE_PATH))).isEqualTo(firstChunk);
        verify(recordingService, times(1)).markEnded(RECORDING_ID);
        assertThat(service.isRecording(MEETING_ID)).isFalse();
    }

    @Test
    @DisplayName("이미 쓴 입장권으로 다시 START하면 INVALID_TICKET으로 거절하고 1008로 닫는다")
    void start_reusedTicket() throws IOException {
        // given
        RecordingStreamService service = streamService();
        String ticket = issueTicket();
        service.start(clientSession("session-1"), REQUEST_ID, startRequest(ticket));
        ClientSession secondSession = clientSession("session-2");

        // when
        service.start(secondSession, REQUEST_ID, startRequest(ticket));

        // then
        assertThat(sentEnvelope().type()).isEqualTo("ERROR");
        assertThat(sentEnvelope().payload()).isEqualTo(
            codec.convertToPayload(RecordingStreamErrorResponseDTO.of(RecordingStreamError.INVALID_TICKET)));
        verify(secondSession.getWebsocketSession()).close(CloseStatus.POLICY_VIOLATION);
        assertThat(secondSession.getBinaryDomain()).isNull();
    }

    @Test
    @DisplayName("입장권 없이 START하면 거절하고 녹음 파일을 만들지 않는다")
    void start_withoutTicket() throws IOException {
        // given
        RecordingStreamService service = streamService();
        ClientSession session = clientSession("session-1");

        // when
        service.start(session, REQUEST_ID, null);

        // then
        assertThat(sentEnvelope().type()).isEqualTo("ERROR");
        verify(session.getWebsocketSession()).close(CloseStatus.POLICY_VIOLATION);
        assertThat(Files.exists(storageDir.resolve(FILE_PATH))).isFalse();
        verify(recordingService, never()).markEnded(any());
    }

    @Test
    @DisplayName("회의가 끝나면 그 회의의 녹음 연결을 정상 종료(1000)로 닫는다")
    void closeMeetingRecordings() throws IOException {
        // given
        RecordingStreamService service = streamService();
        ClientSession session = clientSession("session-1");
        service.start(session, REQUEST_ID, startRequest(issueTicket()));

        // when
        service.closeMeetingRecordings(MEETING_ID);

        // then
        verify(session.getWebsocketSession()).close(CloseStatus.NORMAL);
    }

    private String issueTicket() {
        return ticketStore.issue(RECORDING_ID, MEETING_ID, HOST_ID, FILE_PATH).value();
    }

    private RecordingStreamStartRequestDTO startRequest(String ticket) {
        RecordingStreamStartRequestDTO request = new RecordingStreamStartRequestDTO();
        request.setTicket(ticket);
        return request;
    }

    private WebsocketEnvelope sentEnvelope() throws IOException {
        ArgumentCaptor<WebsocketEnvelope> captor = ArgumentCaptor.forClass(WebsocketEnvelope.class);
        verify(messageSender, atLeastOnce()).send(any(), captor.capture());
        return captor.getValue();
    }

    private ClientSession clientSession(String sessionId) {
        WebSocketSession webSocketSession = mock(WebSocketSession.class);
        when(webSocketSession.getId()).thenReturn(sessionId);
        when(webSocketSession.isOpen()).thenReturn(true);
        return new ClientSession(webSocketSession);
    }

    private byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        new Random(42).nextBytes(bytes);
        return bytes;
    }
}
