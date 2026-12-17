//package sevendwarfs.minty.minty.meeting.controller;
//
//import java.time.LocalDateTime;
//import java.util.List;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.MediaType;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.bean.override.mockito.MockitoBean;
//import org.springframework.test.web.servlet.MockMvc;
//import org.springframework.web.server.ResponseStatusException;
//import sevendwarfs.minty.minty.common.dto.ResponseMessage;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.meeting.dto.MeetingDetailResponseDTO;
//import sevendwarfs.minty.minty.meeting.dto.MeetingParticipantResponseDTO;
//import sevendwarfs.minty.minty.meeting.entity.EventColor;
//import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
//import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
//import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
//import sevendwarfs.minty.minty.meeting.service.MeetingService;
//
//import static org.hamcrest.Matchers.nullValue;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.BDDMockito.given;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//
//// 실제 보안 체인과 JWT 필터를 거쳐 회의 예외 처리기의 응답 형식을 확인한다.
//@SpringBootTest
//@AutoConfigureMockMvc
//@ActiveProfiles("test")
//class MeetingControllerTest {
//
//    private static final String CONFLICT_REASON = "이 시간에는 이미 예약된 회의실입니다. 다른 회의실이나 시간을 골라 주세요.";
//
//    @Autowired
//    private MockMvc mockMvc;
//
//    @Autowired
//    private JwtTokenProvider jwtTokenProvider;
//
//    @MockitoBean
//    private MeetingService meetingService;
//
//    private String bearerToken;
//
//    @BeforeEach
//    void setUp() {
//        bearerToken = "Bearer " + jwtTokenProvider.createAccessToken(1L);
//    }
//
//    @Test
//    @DisplayName("서비스가 409를 던지면 공통 응답 형식으로 상태 코드와 문구를 반환한다")
//    void returnsServiceErrorReason() throws Exception {
//        given(meetingService.createMeeting(any(), any()))
//            .willThrow(new ResponseStatusException(HttpStatus.CONFLICT, CONFLICT_REASON));
//
//        mockMvc.perform(post("/api/meetings")
//                .header(HttpHeaders.AUTHORIZATION, bearerToken)
//                .contentType(MediaType.APPLICATION_JSON)
//                .content(requestBody("주간 회의", "2026-12-20T14:00:00")))
//            .andExpect(status().isConflict())
//            .andExpect(jsonPath("$.status").value(409))
//            .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//            .andExpect(jsonPath("$.data.reason").value(CONFLICT_REASON))
//            .andExpect(jsonPath("$.data.field").value(nullValue()));
//    }
//
//    @Test
//    @DisplayName("입력값 검증에 실패하면 400과 실패한 필드, 문구를 반환한다")
//    void returnsValidationReason() throws Exception {
//        mockMvc.perform(post("/api/meetings")
//                .header(HttpHeaders.AUTHORIZATION, bearerToken)
//                .contentType(MediaType.APPLICATION_JSON)
//                .content(requestBody("", "2026-12-20T14:00:00")))
//            .andExpect(status().isBadRequest())
//            .andExpect(jsonPath("$.status").value(400))
//            .andExpect(jsonPath("$.data.reason").value("회의명은 필수 입력입니다."))
//            .andExpect(jsonPath("$.data.field").value("title"));
//
//        verifyNoInteractions(meetingService);
//    }
//
//    @Test
//    @DisplayName("날짜 형식이 잘못된 요청이면 400과 형식 오류 문구를 반환한다")
//    void returnsInvalidFormatReason() throws Exception {
//        mockMvc.perform(post("/api/meetings")
//                .header(HttpHeaders.AUTHORIZATION, bearerToken)
//                .contentType(MediaType.APPLICATION_JSON)
//                .content(requestBody("주간 회의", "2026-20-20T14:00:00")))
//            .andExpect(status().isBadRequest())
//            .andExpect(jsonPath("$.status").value(400))
//            .andExpect(jsonPath("$.data.reason").value("요청 형식이 올바르지 않습니다."));
//
//        verifyNoInteractions(meetingService);
//    }
//
//    @Test
//    @DisplayName("회의 상세를 조회하면 로그인 회원 ID를 서비스에 넘기고 회의 정보와 참여자 목록을 반환한다")
//    void getMeetingDetail() throws Exception {
//        MeetingDetailResponseDTO response = new MeetingDetailResponseDTO(10L, "주간 회의",
//            LocalDateTime.of(2026, 12, 20, 14, 0), LocalDateTime.of(2026, 12, 20, 15, 0),
//            MeetingStatus.SCHEDULED, EventColor.GRAY, 4, "안건", 2L, "중회의실", null, null, 1L,
//            LocalDateTime.of(2026, 12, 16, 9, 30),
//            List.of(new MeetingParticipantResponseDTO(1L, "주최자", ParticipantRole.HOST, InviteStatus.ACCEPTED),
//                new MeetingParticipantResponseDTO(2L, "참여자", ParticipantRole.ATTENDEE, InviteStatus.PENDING)));
//        given(meetingService.getMeetingDetail(10L, 1L)).willReturn(response);
//
//        mockMvc.perform(get("/api/meetings/10").header(HttpHeaders.AUTHORIZATION, bearerToken))
//            .andExpect(status().isOk())
//            .andExpect(jsonPath("$.status").value(200))
//            .andExpect(jsonPath("$.data.meetingId").value(10))
//            .andExpect(jsonPath("$.data.title").value("주간 회의"))
//            .andExpect(jsonPath("$.data.startAt").value("2026-12-20T14:00:00"))
//            .andExpect(jsonPath("$.data.meetingRoomName").value("중회의실"))
//            .andExpect(jsonPath("$.data.location").value(nullValue()))
//            .andExpect(jsonPath("$.data.hostId").value(1))
//            .andExpect(jsonPath("$.data.createdAt").value("2026-12-16T09:30:00"))
//            .andExpect(jsonPath("$.data.participants[0].role").value("HOST"))
//            .andExpect(jsonPath("$.data.participants[1].name").value("참여자"))
//            .andExpect(jsonPath("$.data.participants[1].inviteStatus").value("PENDING"));
//    }
//
//    @Test
//    @DisplayName("상세 조회 권한이 없으면 공통 응답 형식으로 403과 문구를 반환한다")
//    void returnsForbiddenForMeetingDetail() throws Exception {
//        given(meetingService.getMeetingDetail(10L, 1L))
//            .willThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "회의를 조회할 권한이 없습니다."));
//
//        mockMvc.perform(get("/api/meetings/10").header(HttpHeaders.AUTHORIZATION, bearerToken))
//            .andExpect(status().isForbidden())
//            .andExpect(jsonPath("$.status").value(403))
//            .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//            .andExpect(jsonPath("$.data.reason").value("회의를 조회할 권한이 없습니다."));
//    }
//
//    @Test
//    @DisplayName("로그인하지 않고 회의 상세를 조회하면 401을 반환한다")
//    void rejectsMeetingDetailWithoutLogin() throws Exception {
//        mockMvc.perform(get("/api/meetings/10"))
//            .andExpect(status().isUnauthorized());
//
//        verifyNoInteractions(meetingService);
//    }
//
//    private String requestBody(String title, String startAt) {
//        return """
//            {
//              "meetingRoomId": 1,
//              "title": "%s",
//              "startAt": "%s",
//              "endAt": "2026-12-20T15:00:00",
//              "maxParticipants": 4
//            }
//            """.formatted(title, startAt);
//    }
//}
