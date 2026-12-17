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
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.bean.override.mockito.MockitoBean;
//import org.springframework.test.web.servlet.MockMvc;
//import sevendwarfs.minty.minty.common.dto.ResponseMessage;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.meeting.dto.MeetingRoomResponseDTO;
//import sevendwarfs.minty.minty.meeting.service.MeetingRoomService;
//
//import static org.hamcrest.Matchers.nullValue;
//import static org.mockito.BDDMockito.given;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//
//// 실제 보안 체인과 JWT 필터를 거쳐 회의실 목록 응답 형식과 시간 값 변환을 확인한다.
//@SpringBootTest
//@AutoConfigureMockMvc
//@ActiveProfiles("test")
//class MeetingRoomControllerTest {
//
//    private static final Long MEMBER_ID = 1L;
//
//    @Autowired
//    private MockMvc mockMvc;
//
//    @Autowired
//    private JwtTokenProvider jwtTokenProvider;
//
//    @MockitoBean
//    private MeetingRoomService meetingRoomService;
//
//    private String bearerToken;
//
//    @BeforeEach
//    void setUp() {
//        bearerToken = "Bearer " + jwtTokenProvider.createAccessToken(MEMBER_ID);
//    }
//
//    @Test
//    @DisplayName("시간 없이 조회하면 예약 가능 여부를 null로 반환한다")
//    void findMeetingRoomsWithoutTime() throws Exception {
//        given(meetingRoomService.findMeetingRooms(MEMBER_ID, null, null))
//            .willReturn(List.of(new MeetingRoomResponseDTO(1L, "소회의실", 6, null)));
//
//        mockMvc.perform(get("/api/meeting-rooms").header(HttpHeaders.AUTHORIZATION, bearerToken))
//            .andExpect(status().isOk())
//            .andExpect(jsonPath("$.data[0].id").value(1))
//            .andExpect(jsonPath("$.data[0].name").value("소회의실"))
//            .andExpect(jsonPath("$.data[0].capacity").value(6))
//            .andExpect(jsonPath("$.data[0].available").value(nullValue()));
//    }
//
//    @Test
//    @DisplayName("시간과 함께 조회하면 시간을 변환해 서비스에 넘기고 예약 가능 여부를 반환한다")
//    void findMeetingRoomsWithTime() throws Exception {
//        LocalDateTime startAt = LocalDateTime.of(2026, 12, 20, 14, 0);
//        LocalDateTime endAt = LocalDateTime.of(2026, 12, 20, 15, 0);
//        given(meetingRoomService.findMeetingRooms(MEMBER_ID, startAt, endAt))
//            .willReturn(List.of(new MeetingRoomResponseDTO(2L, "대회의실", 12, false)));
//
//        mockMvc.perform(get("/api/meeting-rooms")
//                .param("startAt", "2026-12-20T14:00:00")
//                .param("endAt", "2026-12-20T15:00:00")
//                .header(HttpHeaders.AUTHORIZATION, bearerToken))
//            .andExpect(status().isOk())
//            .andExpect(jsonPath("$.data[0].id").value(2))
//            .andExpect(jsonPath("$.data[0].available").value(false));
//    }
//
//    @Test
//    @DisplayName("시간 형식이 잘못되면 공통 응답 형식으로 400과 필드 이름을 반환한다")
//    void rejectsInvalidTimeFormat() throws Exception {
//        mockMvc.perform(get("/api/meeting-rooms")
//                .param("startAt", "abc")
//                .param("endAt", "2026-12-20T15:00:00")
//                .header(HttpHeaders.AUTHORIZATION, bearerToken))
//            .andExpect(status().isBadRequest())
//            .andExpect(jsonPath("$.status").value(400))
//            .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//            .andExpect(jsonPath("$.data.reason").value("요청 형식이 올바르지 않습니다."))
//            .andExpect(jsonPath("$.data.field").value("startAt"));
//        verifyNoInteractions(meetingRoomService);
//    }
//
//    @Test
//    @DisplayName("로그인하지 않으면 401을 반환한다")
//    void rejectsWithoutLogin() throws Exception {
//        mockMvc.perform(get("/api/meeting-rooms"))
//            .andExpect(status().isUnauthorized());
//    }
//}
