//package sevendwarfs.minty.minty.minutes.controller;
//
//import java.util.List;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.params.ParameterizedTest;
//import org.junit.jupiter.params.provider.EnumSource;
//import org.junit.jupiter.params.provider.NullSource;
//import org.junit.jupiter.params.provider.ValueSource;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.dao.IncorrectResultSizeDataAccessException;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
//import org.springframework.http.HttpHeaders;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.bean.override.mockito.MockitoBean;
//import org.springframework.test.web.servlet.MockMvc;
//import sevendwarfs.minty.minty.common.dto.ResponseMessage;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO;
//import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MeetingDTO;
//import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.MinutesDTO;
//import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ParticipantDTO;
//import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ParticipantNameDTO;
//import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.TranscriptDTO;
//import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO.ViewerDTO;
//import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
//import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
//import sevendwarfs.minty.minty.minutes.exception.MinutesException;
//import sevendwarfs.minty.minty.minutes.service.MeetingMinutesService;
//import tools.jackson.databind.json.JsonMapper;
//
//import static org.hamcrest.Matchers.equalTo;
//import static org.hamcrest.Matchers.nullValue;
//import static org.mockito.BDDMockito.given;
//import static org.mockito.Mockito.never;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.START_AT;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
//
//// 실제 보안 체인과 JWT 필터를 거치도록 전체 컨텍스트로 검증한다.
//@SpringBootTest
//@AutoConfigureMockMvc
//@ActiveProfiles("test")
//class MeetingMinutesControllerTest {
//
//    // 발급 시각보다 앞선 만료 시각을 만들어 대기 없이 만료 토큰을 얻는다.
//    private static final long EXPIRED_TOKEN_LIFETIME_MILLIS = -60_000L;
//
//    @Autowired
//    private MockMvc mockMvc;
//
//    @Autowired
//    private JwtTokenProvider jwtTokenProvider;
//
//    @Value("${jwt.secret}")
//    private String jwtSecret;
//
//    @MockitoBean
//    private MeetingMinutesService meetingMinutesService;
//
//    @Test
//    @DisplayName("조회 성공 응답은 날짜 문자열과 역할과 숫자 버전을 반환한다")
//    void findMeetingMinutes_success() throws Exception {
//        // given
//        ParticipantNameDTO host = new ParticipantNameDTO(100L, "홍길동");
//        MeetingDTO meeting = new MeetingDTO(10L, "주간 회의", "ENDED",
//                START_AT, START_AT.plusHours(1), null, null, "진행 상황 공유", host,
//                List.of(new ParticipantDTO(100L, "홍길동", "HOST", START_AT)));
//        MinutesDTO minutes = new MinutesDTO(MinutesStatus.COMPLETED,
//                JsonMapper.builder().build().readTree(minutesDocument()),
//                3, host, START_AT.plusHours(1));
//        MeetingMinutesResponseDTO response = new MeetingMinutesResponseDTO(meeting,
//                new TranscriptDTO("DONE", "  단일 녹음 첫 줄\n\n두 번째 줄  \n"), minutes,
//                new ViewerDTO(100L, "홍길동", true));
//        given(meetingMinutesService.findMeetingMinutes(10L, 1L)).willReturn(response);
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.message").value(ResponseMessage.SUCCESS.getMessage()))
//                .andExpect(jsonPath("$.data.meeting.startAt").isString())
//                .andExpect(jsonPath("$.data.meeting.startAt").value("2026-12-15T14:00:00"))
//                .andExpect(jsonPath("$.data.meeting.participants[0].role").value("HOST"))
//                .andExpect(jsonPath("$.data.transcript.status").value("DONE"))
//                .andExpect(jsonPath("$.data.transcript.content").value("  단일 녹음 첫 줄\n\n두 번째 줄  \n"))
//                .andExpect(jsonPath("$.data.transcript.segments").doesNotExist())
//                .andExpect(jsonPath("$.data.minutes.version").isNumber())
//                .andExpect(jsonPath("$.data.minutes.version").value(3))
//                .andExpect(jsonPath("$.data.minutes.content").isMap())
//                .andExpect(jsonPath("$.data.minutes.content.type").value("doc"))
//                .andExpect(jsonPath("$.data.minutes.summary").doesNotExist())
//                .andExpect(jsonPath("$.data.minutes.decisions").doesNotExist())
//                .andExpect(jsonPath("$.data.minutes.actionItems").doesNotExist())
//                .andExpect(jsonPath("$.data.viewer.participantId").value(100))
//                .andExpect(jsonPath("$.data.viewer.name").value("홍길동"))
//                .andExpect(jsonPath("$.data.viewer.canEdit").value(true));
//        verify(meetingMinutesService).findMeetingMinutes(10L, 1L);
//    }
//
//    @ParameterizedTest
//    @NullSource
//    @ValueSource(strings = {"PROCESSING", "FAILED"})
//    @DisplayName("회의 내용이 없거나 완료되지 않았으면 전문 필드를 null로 반환한다")
//    void findMeetingMinutes_transcriptWithoutContent(String transcriptStatus) throws Exception {
//        // given
//        MeetingDTO meeting = new MeetingDTO(10L, "주간 회의", "ENDED",
//                START_AT, START_AT.plusHours(1), null, null, null, null, List.of());
//        MeetingMinutesResponseDTO response = new MeetingMinutesResponseDTO(meeting,
//                new TranscriptDTO(transcriptStatus, null), new MinutesDTO(null, null, null, null, null),
//                new ViewerDTO(100L, "홍길동", false));
//        given(meetingMinutesService.findMeetingMinutes(10L, 1L)).willReturn(response);
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.data.transcript.status").value(equalTo(transcriptStatus)))
//                .andExpect(jsonPath("$.data.transcript.content").value(nullValue()))
//                .andExpect(jsonPath("$.data.transcript.segments").doesNotExist());
//    }
//
//    @ParameterizedTest
//    @EnumSource(value = MinutesErrorCode.class, names = {"MEETING_NOT_FOUND", "MEETING_ACCESS_DENIED"})
//    @DisplayName("403과 404는 공통 실패 응답 형식으로 반환한다")
//    void findMeetingMinutes_businessFailure(MinutesErrorCode code) throws Exception {
//        // given
//        given(meetingMinutesService.findMeetingMinutes(10L, 1L)).willThrow(new MinutesException(code));
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().is(code.getStatus().value()))
//                .andExpect(jsonPath("$.status").value(code.getStatus().value()))
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.code").value(code.name()))
//                .andExpect(jsonPath("$.data.detail").isEmpty());
//    }
//
//    @Test
//    @DisplayName("중복 전사 단건 예외는 기존 서버 오류 응답으로 반환한다")
//    void findMeetingMinutes_duplicateTranscripts() throws Exception {
//        // given
//        given(meetingMinutesService.findMeetingMinutes(10L, 1L))
//                .willThrow(new IncorrectResultSizeDataAccessException(1, 2));
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().isInternalServerError())
//                .andExpect(jsonPath("$.status").value(500))
//                .andExpect(jsonPath("$.data.code").value("INTERNAL_ERROR"))
//                .andExpect(jsonPath("$.data.detail").isEmpty());
//    }
//
//    @Test
//    @DisplayName("액세스 토큰이 없으면 401을 반환한다")
//    void findMeetingMinutes_missingToken() throws Exception {
//        // given
//        String path = "/api/meetings/10/minutes";
//
//        // when & then
//        mockMvc.perform(get(path))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.status").value(401))
//                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
//        verifyNoInteractions(meetingMinutesService);
//    }
//
//    @ParameterizedTest
//    @ValueSource(strings = {"1", "invalid"})
//    @DisplayName("개발용 회원 헤더만 보내면 인증되지 않아 401을 반환한다")
//    void findMeetingMinutes_legacyMemberHeaderOnly(String memberHeader) throws Exception {
//        // given
//        String path = "/api/meetings/10/minutes";
//
//        // when & then
//        mockMvc.perform(get(path).header("X-Member-Id", memberHeader))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.status").value(401))
//                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
//        verifyNoInteractions(meetingMinutesService);
//    }
//
//    @Test
//    @DisplayName("개발용 회원 헤더가 함께 와도 토큰의 회원 ID로만 조회한다")
//    void findMeetingMinutes_ignoresLegacyMemberHeader() throws Exception {
//        // given
//        given(meetingMinutesService.findMeetingMinutes(10L, 1L)).willReturn(emptyResponse());
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes")
//                        .header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .header("X-Member-Id", 999L))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200));
//        verify(meetingMinutesService).findMeetingMinutes(10L, 1L);
//        verify(meetingMinutesService, never()).findMeetingMinutes(10L, 999L);
//    }
//
//    @Test
//    @DisplayName("형식이 잘못된 토큰은 401 INVALID_TOKEN을 반환한다")
//    void findMeetingMinutes_malformedToken() throws Exception {
//        // given
//        String authorization = JwtTokenProvider.BEARER_PREFIX + "not-a-jwt";
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, authorization))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.status").value(401))
//                .andExpect(jsonPath("$.data.code").value("INVALID_TOKEN"));
//        verifyNoInteractions(meetingMinutesService);
//    }
//
//    @Test
//    @DisplayName("서명이 맞지 않는 토큰은 401 INVALID_TOKEN을 반환한다")
//    void findMeetingMinutes_forgedToken() throws Exception {
//        // given
//        // 회원 1의 헤더·본문에 회원 2의 서명을 붙여 본문을 바꾼 토큰을 흉내 낸다.
//        String[] memberOneParts = jwtTokenProvider.createAccessToken(1L).split("\\.");
//        String[] memberTwoParts = jwtTokenProvider.createAccessToken(2L).split("\\.");
//        String forgedToken = memberOneParts[0] + "." + memberOneParts[1] + "." + memberTwoParts[2];
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes")
//                        .header(HttpHeaders.AUTHORIZATION, JwtTokenProvider.BEARER_PREFIX + forgedToken))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.status").value(401))
//                .andExpect(jsonPath("$.data.code").value("INVALID_TOKEN"));
//        verifyNoInteractions(meetingMinutesService);
//    }
//
//    @Test
//    @DisplayName("만료된 토큰은 401 TOKEN_EXPIRED를 반환한다")
//    void findMeetingMinutes_expiredToken() throws Exception {
//        // given
//        JwtTokenProvider expiredTokenProvider = new JwtTokenProvider(jwtSecret, EXPIRED_TOKEN_LIFETIME_MILLIS);
//        String authorization = JwtTokenProvider.BEARER_PREFIX + expiredTokenProvider.createAccessToken(1L);
//
//        // when & then
//        mockMvc.perform(get("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, authorization))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.status").value(401))
//                .andExpect(jsonPath("$.data.code").value("TOKEN_EXPIRED"));
//        verifyNoInteractions(meetingMinutesService);
//    }
//
//    @Test
//    @DisplayName("회의 ID 타입이 잘못되면 400을 반환한다")
//    void findMeetingMinutes_invalidMeetingId() throws Exception {
//        // given
//        String path = "/api/meetings/invalid/minutes";
//
//        // when & then
//        mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().isBadRequest())
//                .andExpect(jsonPath("$.status").value(400))
//                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
//        verifyNoInteractions(meetingMinutesService);
//    }
//
//    private String bearer(Long memberId) {
//        return JwtTokenProvider.BEARER_PREFIX + jwtTokenProvider.createAccessToken(memberId);
//    }
//
//    private MeetingMinutesResponseDTO emptyResponse() {
//        MeetingDTO meeting = new MeetingDTO(10L, "주간 회의", "ENDED",
//                START_AT, START_AT.plusHours(1), null, null, null, null, List.of());
//        return new MeetingMinutesResponseDTO(meeting, new TranscriptDTO(null, null),
//                new MinutesDTO(null, null, null, null, null), new ViewerDTO(100L, "홍길동", false));
//    }
//}
