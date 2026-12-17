package sevendwarfs.minty.minty.minutes.controller;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
import sevendwarfs.minty.minty.minutes.exception.MinutesException;
import sevendwarfs.minty.minty.minutes.service.MeetingMinutesPdfService;
import sevendwarfs.minty.minty.minutes.service.MeetingMinutesPdfService.PdfFile;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 실제 보안 체인과 JWT 필터를 거치도록 전체 컨텍스트로 검증한다.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MeetingMinutesPdfControllerTest {

    // 발급 시각보다 앞선 만료 시각을 만들어 대기 없이 만료 토큰을 얻는다.
    private static final long EXPIRED_TOKEN_LIFETIME_MILLIS = -60_000L;

    private static final long ACTIVE_MEMBER_ID = 1L;
    private static final long INACTIVE_MEMBER_ID = 3L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @MockitoBean
    private MeetingMinutesPdfService pdfService;

    // JWT 필터가 회원 상태를 확인하므로 활성 회원 여부만 대역으로 정한다.
    @MockitoBean
    private MemberRepository memberRepository;

    @BeforeEach
    void setUpActiveMember() {
        given(memberRepository.existsByIdAndStatusAndWithdrawnAtIsNull(ACTIVE_MEMBER_ID, MemberStatus.ACTIVE))
                .willReturn(true);
    }

    @Test
    @DisplayName("PDF 내려받기 성공 응답은 application/pdf와 한글 파일 이름 헤더를 반환한다")
    void downloadPdf_success() throws Exception {
        // given
        byte[] pdf = "%PDF-1.7 test".getBytes(StandardCharsets.US_ASCII);
        given(pdfService.createPdf(10L, 1L)).willReturn(new PdfFile("주간 회의_2026-12-15.pdf", pdf));

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("filename*=UTF-8''")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("%EC%A3%BC%EA%B0%84%20%ED%9A%8C%EC%9D%98_2026-12-15.pdf")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().bytes(pdf));
    }

    @Test
    @DisplayName("회의 참여자가 아니면 403을 공통 실패 JSON 형식으로 반환한다")
    void downloadPdf_forbidden() throws Exception {
        // given
        given(pdfService.createPdf(10L, 1L))
                .willThrow(new MinutesException(MinutesErrorCode.MEETING_ACCESS_DENIED));

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.data.code").value("MEETING_ACCESS_DENIED"));
    }

    @Test
    @DisplayName("회의가 없으면 404를 공통 실패 JSON 형식으로 반환한다")
    void downloadPdf_meetingNotFound() throws Exception {
        // given
        given(pdfService.createPdf(10L, 1L))
                .willThrow(new MinutesException(MinutesErrorCode.MEETING_NOT_FOUND));

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("요청 처리에 실패했습니다."))
                .andExpect(jsonPath("$.data.code").value("MEETING_NOT_FOUND"))
                .andExpect(jsonPath("$.data.detail").doesNotExist());
    }

    @Test
    @DisplayName("회의록이 배포되지 않았으면 409 MINUTES_NOT_PUBLISHED를 공통 실패 JSON 형식으로 반환한다")
    void downloadPdf_notPublished() throws Exception {
        // given
        given(pdfService.createPdf(10L, 1L))
                .willThrow(new MinutesException(MinutesErrorCode.MINUTES_NOT_PUBLISHED));

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("요청 처리에 실패했습니다."))
                .andExpect(jsonPath("$.data.code").value("MINUTES_NOT_PUBLISHED"))
                .andExpect(jsonPath("$.data.detail").doesNotExist());
    }

    @ParameterizedTest
    @EnumSource(value = MinutesErrorCode.class, names = {"MINUTES_NOT_READY", "MINUTES_NOT_PUBLISHED"})
    @DisplayName("회의록이 아직 없으면 409를 공통 실패 JSON 형식으로 반환한다")
    void downloadPdf_notReady(MinutesErrorCode code) throws Exception {
        // given
        given(pdfService.createPdf(10L, 1L)).willThrow(new MinutesException(code));

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.code").value(code.name()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"docx", "PDF", ""})
    @DisplayName("format이 pdf가 아니면 400 INVALID_INPUT을 반환하고 조회하지 않는다")
    void downloadPdf_invalidFormat(String format) throws Exception {
        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", format)
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
        verifyNoInteractions(pdfService);
    }

    @Test
    @DisplayName("format이 없으면 400 INVALID_INPUT을 반환한다")
    void downloadPdf_missingFormat() throws Exception {
        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export")
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
        verifyNoInteractions(pdfService);
    }

    @Test
    @DisplayName("인증 정보가 없으면 401 UNAUTHORIZED를 반환하고 조회하지 않는다")
    void downloadPdf_unauthenticated() throws Exception {
        // given
        String path = "/api/meetings/10/minutes/export?format=pdf";

        // when & then
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
        verifyNoInteractions(pdfService);
    }

    @Test
    @DisplayName("X-Member-Id 헤더만 있으면 401 UNAUTHORIZED를 반환하고 조회하지 않는다")
    void downloadPdf_memberIdHeaderOnly() throws Exception {
        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header("X-Member-Id", 1L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
        verifyNoInteractions(pdfService);
    }

    @Test
    @DisplayName("토큰과 다른 X-Member-Id가 함께 오면 토큰의 회원 ID만 서비스에 전달한다")
    void downloadPdf_ignoresMemberIdHeader() throws Exception {
        // given
        byte[] pdf = "%PDF-1.7 test".getBytes(StandardCharsets.US_ASCII);
        given(pdfService.createPdf(10L, 1L)).willReturn(new PdfFile("주간 회의_2026-12-15.pdf", pdf));

        // when
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(1L))
                        .header("X-Member-Id", 2L))
                .andExpect(status().isOk())
                .andExpect(content().bytes(pdf));

        // then
        verify(pdfService).createPdf(10L, 1L);
        verifyNoMoreInteractions(pdfService);
    }

    @Test
    @DisplayName("유효한 토큰이어도 활성 회원이 아니면 401 UNAUTHORIZED를 반환하고 조회하지 않는다")
    void downloadPdf_inactiveMember() throws Exception {
        // given
        String token = bearer(INACTIVE_MEMBER_ID);

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
        verifyNoInteractions(pdfService);
    }

    @Test
    @DisplayName("형식이 잘못된 토큰이면 401 INVALID_TOKEN을 반환하고 조회하지 않는다")
    void downloadPdf_malformedToken() throws Exception {
        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.code").value("INVALID_TOKEN"));
        verifyNoInteractions(pdfService);
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰이면 401 INVALID_TOKEN을 반환하고 조회하지 않는다")
    void downloadPdf_tokenSignedWithOtherKey() throws Exception {
        // given
        String otherSecret = new StringBuilder(jwtSecret).reverse().toString();
        String token = new JwtTokenProvider(otherSecret, 60_000L).createAccessToken(2L);

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, JwtTokenProvider.BEARER_PREFIX + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.code").value("INVALID_TOKEN"));
        verifyNoInteractions(pdfService);
    }

    @Test
    @DisplayName("만료된 토큰이면 401 TOKEN_EXPIRED를 반환하고 조회하지 않는다")
    void downloadPdf_expiredToken() throws Exception {
        // given
        String token = new JwtTokenProvider(jwtSecret, EXPIRED_TOKEN_LIFETIME_MILLIS).createAccessToken(1L);

        // when & then
        mockMvc.perform(get("/api/meetings/10/minutes/export").param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, JwtTokenProvider.BEARER_PREFIX + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.code").value("TOKEN_EXPIRED"));
        verifyNoInteractions(pdfService);
    }

    private String bearer(Long memberId) {
        return JwtTokenProvider.BEARER_PREFIX + jwtTokenProvider.createAccessToken(memberId);
    }
}
