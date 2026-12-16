package sevendwarfs.minty.minty.recording.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.recording.dto.RecordingStartResponseDTO;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.repository.RecordingMeetingAccessRepository;
import sevendwarfs.minty.minty.recording.repository.RecordingRepository;

import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecordingServiceTest {

    private static final Long MEETING_ID = 12L;
    private static final Long HOST_ID = 1L;
    private static final Long OTHER_MEMBER_ID = 2L;
    private static final Long RECORDING_ID = 100L;

    @TempDir
    Path storageDir;

    private final RecordingRepository recordingRepository = mock(RecordingRepository.class);
    private final RecordingMeetingAccessRepository meetingAccessRepository =
        mock(RecordingMeetingAccessRepository.class);
    private final RecordingTicketStore ticketStore = new RecordingTicketStore();

    private RecordingService recordingService() {
        return new RecordingService(recordingRepository, meetingAccessRepository, ticketStore,
            new RecordingFileStorage(storageDir.toString()));
    }

    @Test
    @DisplayName("주최자가 진행 가능한 회의에서 시작하면 녹음 행을 만들고 한 번 쓸 입장권을 준다")
    void startRecording_success() {
        // given
        Meeting meeting = meeting(MeetingStatus.IN_PROGRESS);
        when(meetingAccessRepository.findMeetingWithHost(MEETING_ID)).thenReturn(Optional.of(meeting));
        when(recordingRepository.save(any(Recording.class))).thenAnswer(invocation -> {
            Recording recording = invocation.getArgument(0);
            ReflectionTestUtils.setField(recording, "id", RECORDING_ID);
            return recording;
        });

        // when
        RecordingStartResponseDTO response = recordingService().startRecording(MEETING_ID, HOST_ID);

        // then
        assertThat(response.getRecordingId()).isEqualTo(RECORDING_ID);
        assertThat(response.getTicketExpiresInSeconds()).isEqualTo(30);
        RecordingTicket ticket = ticketStore.consume(response.getTicket()).orElseThrow();
        assertThat(ticket.recordingId()).isEqualTo(RECORDING_ID);
        assertThat(ticket.memberId()).isEqualTo(HOST_ID);
        assertThat(ticket.filePath()).startsWith("meeting-12/").endsWith(".webm");
    }

    @Test
    @DisplayName("주최자가 아니면 403으로 거절하고 녹음을 만들지 않는다")
    void startRecording_notHost() {
        // given
        Meeting meeting = meeting(MeetingStatus.IN_PROGRESS);
        when(meetingAccessRepository.findMeetingWithHost(MEETING_ID)).thenReturn(Optional.of(meeting));

        // when & then
        assertThatThrownBy(() -> recordingService().startRecording(MEETING_ID, OTHER_MEMBER_ID))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
        verify(recordingRepository, never()).save(any());
    }

    @Test
    @DisplayName("끝난 회의는 409로 거절한다")
    void startRecording_endedMeeting() {
        // given
        Meeting meeting = meeting(MeetingStatus.ENDED);
        when(meetingAccessRepository.findMeetingWithHost(MEETING_ID)).thenReturn(Optional.of(meeting));

        // when & then
        assertThatThrownBy(() -> recordingService().startRecording(MEETING_ID, HOST_ID))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
        verify(recordingRepository, never()).save(any());
    }

    @Test
    @DisplayName("없는 회의는 404로 거절한다")
    void startRecording_meetingNotFound() {
        // given
        when(meetingAccessRepository.findMeetingWithHost(MEETING_ID)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> recordingService().startRecording(MEETING_ID, HOST_ID))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
    }

    private Meeting meeting(MeetingStatus status) {
        Member host = mock(Member.class);
        when(host.getId()).thenReturn(HOST_ID);
        Meeting meeting = mock(Meeting.class);
        when(meeting.getHost()).thenReturn(host);
        when(meeting.getStatus()).thenReturn(status);
        return meeting;
    }
}
