package sevendwarfs.minty.minty.minutes.controller;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import sevendwarfs.minty.minty.common.dto.ResponseMessage;
import sevendwarfs.minty.minty.common.exception.BusinessException;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.meeting.exception.MeetingErrorCode;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.MeetingDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.MinutesDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ParticipantDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ParticipantNameDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.TranscriptDTO;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO.ViewerDTO;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.service.MeetingRecordService;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.START_AT;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.minutesDocument;

@WebMvcTest(MeetingRecordController.class)
class MeetingRecordControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MeetingRecordService meetingRecordService;

    @Test
    @DisplayName("조회 성공 응답은 날짜 문자열과 역할과 숫자 버전을 반환한다")
    void findMeetingRecord_success() throws Exception {
        // given
        ParticipantNameDTO host = new ParticipantNameDTO(100L, "홍길동");
        MeetingDTO meeting = new MeetingDTO(10L, "주간 회의", MeetingStatus.ENDED,
                START_AT, START_AT.plusHours(1), null, null, "진행 상황 공유", host,
                List.of(new ParticipantDTO(100L, "홍길동", ParticipantRole.HOST, START_AT)));
        MinutesDTO minutes = new MinutesDTO(MinutesStatus.COMPLETED,
                JsonMapper.builder().build().readTree(minutesDocument()),
                3, host, START_AT.plusHours(1));
        MeetingRecordResponseDTO response = new MeetingRecordResponseDTO(
                meeting, new TranscriptDTO(null, null), minutes, new ViewerDTO(100L, "홍길동", true));
        given(meetingRecordService.findMeetingRecord(10L, 1L)).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes").header("X-Member-Id", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.message").value(ResponseMessage.SUCCESS.getMessage()))
                .andExpect(jsonPath("$.data.meeting.startAt").isString())
                .andExpect(jsonPath("$.data.meeting.startAt").value("2026-12-15T14:00:00"))
                .andExpect(jsonPath("$.data.meeting.participants[0].role").value("HOST"))
                .andExpect(jsonPath("$.data.minutes.version").isNumber())
                .andExpect(jsonPath("$.data.minutes.version").value(3))
                .andExpect(jsonPath("$.data.minutes.content").isMap())
                .andExpect(jsonPath("$.data.minutes.content.type").value("doc"))
                .andExpect(jsonPath("$.data.minutes.summary").doesNotExist())
                .andExpect(jsonPath("$.data.minutes.decisions").doesNotExist())
                .andExpect(jsonPath("$.data.minutes.actionItems").doesNotExist())
                .andExpect(jsonPath("$.data.viewer.participantId").value(100))
                .andExpect(jsonPath("$.data.viewer.name").value("홍길동"))
                .andExpect(jsonPath("$.data.viewer.canEdit").value(true));
    }

    @ParameterizedTest
    @EnumSource(MeetingErrorCode.class)
    @DisplayName("403과 404는 공통 실패 응답 형식으로 반환한다")
    void findMeetingRecord_businessFailure(MeetingErrorCode code) throws Exception {
        // given
        given(meetingRecordService.findMeetingRecord(10L, 1L)).willThrow(new BusinessException(code));

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes").header("X-Member-Id", 1L))
                .andExpect(status().is(code.getStatus().value()))
                .andExpect(jsonPath("$.status").value(code.getStatus().value()))
                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
                .andExpect(jsonPath("$.data.code").value(code.name()))
                .andExpect(jsonPath("$.data.detail").isEmpty());
    }

    @Test
    @DisplayName("로그인 회원 헤더가 없으면 401을 반환한다")
    void findMeetingRecord_missingMemberHeader() throws Exception {
        // given
        String path = "/api/meetings/10/minutes";

        // when & then
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
        verifyNoInteractions(meetingRecordService);
    }

    @Test
    @DisplayName("회의 ID 타입이 잘못되면 400을 반환한다")
    void findMeetingRecord_invalidMeetingId() throws Exception {
        // given
        String path = "/api/meetings/invalid/minutes";

        // when & then
        mockMvc.perform(get(path).header("X-Member-Id", 1L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
        verifyNoInteractions(meetingRecordService);
    }

    @Test
    @DisplayName("로그인 회원 헤더 타입이 잘못되면 400을 반환한다")
    void findMeetingRecord_invalidMemberId() throws Exception {
        // given
        String path = "/api/meetings/10/minutes";

        // when & then
        mockMvc.perform(get(path).header("X-Member-Id", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
        verifyNoInteractions(meetingRecordService);
    }
}

