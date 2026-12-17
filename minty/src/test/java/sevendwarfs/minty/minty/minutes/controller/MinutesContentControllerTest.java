//package sevendwarfs.minty.minty.minutes.controller;

//import java.util.function.Supplier;
//import java.util.stream.Stream;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.params.ParameterizedTest;
//import org.junit.jupiter.params.provider.MethodSource;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.MediaType;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.bean.override.mockito.MockitoBean;
//import org.springframework.test.web.servlet.MockMvc;
//import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
//import sevendwarfs.minty.minty.common.dto.ResponseMessage;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.EditorDTO;
//import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.PublishDTO;
//import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.EditHistoryDTO;
//import sevendwarfs.minty.minty.minutes.dto.MinutesResponseDTO.SaveDTO;
//import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
//import sevendwarfs.minty.minty.minutes.exception.MinutesException;
//import sevendwarfs.minty.minty.minutes.service.MinutesContentService;
//import sevendwarfs.minty.minty.minutes.service.MinutesRevisionService;
//import tools.jackson.databind.json.JsonMapper;

//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.eq;
//import static org.mockito.BDDMockito.given;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.mockito.Mockito.verifyNoMoreInteractions;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.START_AT;

//@SpringBootTest
//@ActiveProfiles("test")
//@AutoConfigureMockMvc
//class MinutesContentControllerTest {

//    private static final Long TOKEN_MEMBER_ID = 7L;
//    private static final Long LEGACY_HEADER_MEMBER_ID = 99L;
//    private static final String LEGACY_MEMBER_HEADER = "X-Member-Id";
//    private static final String INVALID_BEARER = JwtTokenProvider.BEARER_PREFIX + "invalid-token";
//    private static final long EXPIRED_TOKEN_LIFETIME_MILLIS = -60_000L;
//    private static final String SAVE_BODY = """
//            {"baseVersion":0,"content":{"type":"doc","content":[{"type":"paragraph"}]}}
//            """;
//    private static final String BASE_VERSION_BODY = "{\"baseVersion\":4}";

//    @Autowired
//    private MockMvc mockMvc;
//    @Autowired
//    private JwtTokenProvider tokenProvider;
//    @Value("${jwt.secret}")
//    private String jwtSecret;
//    @MockitoBean
//    private MinutesContentService contentService;
//    @MockitoBean
//    private MinutesRevisionService revisionService;

//    @Test
//    @DisplayName("저장 성공 응답은 버전과 기록 번호와 수정자와 한국 시간 문자열을 반환한다")
//    void updateContent_success() throws Exception {
//        // given
//        var mapper = JsonMapper.builder().build();
//        var doc = mapper.readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}");
//        given(contentService.updateContent(10L, 1L, 0, doc))
//                .willReturn(new SaveDTO(1, 2, new EditorDTO(100L, "홍길동"), START_AT));

//        // when & then
//        mockMvc.perform(patch("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .contentType(MediaType.APPLICATION_JSON).content("""
//                                {"baseVersion":0,"content":{"type":"doc","content":[{"type":"paragraph"}]}}
//                                """))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.SUCCESS.getMessage()))
//                .andExpect(jsonPath("$.data.version").value(1))
//                .andExpect(jsonPath("$.data.revisionNo").value(2))
//                .andExpect(jsonPath("$.data.lastEditor.participantId").value(100))
//                .andExpect(jsonPath("$.data.lastEditor.name").value("홍길동"))
//                .andExpect(jsonPath("$.data.updatedAt").value("2026-12-15T14:00:00"));
//    }

//    @Test
//    @DisplayName("기준 버전이 없으면 서비스 호출 없이 400을 반환한다")
//    void updateContent_missingVersion() throws Exception {
//        // given & when & then
//        mockMvc.perform(patch("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .contentType(MediaType.APPLICATION_JSON).content("""
//                                {"content":{"type":"doc","content":[{"type":"paragraph"}]}}
//                                """))
//                .andExpect(status().isBadRequest())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.detail[0]").value("baseVersion"));
//        verifyNoInteractions(contentService);
//    }

//    @Test
//    @DisplayName("문서 검증 오류는 본문 대신 어긴 표시 종류만 반환한다")
//    void updateContent_safeDetail() throws Exception {
//        // given
//        given(contentService.updateContent(eq(10L), eq(1L), eq(0), any()))
//                .willThrow(new MinutesException(MinutesErrorCode.INVALID_MINUTES_CONTENT, "highlight"));

//        // when & then
//        mockMvc.perform(patch("/api/meetings/10/minutes").header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .contentType(MediaType.APPLICATION_JSON).content("""
//                                {"baseVersion":0,"content":{"type":"doc","content":[{"type":"paragraph"}]}}
//                                """))
//                .andExpect(status().isBadRequest())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.code").value("INVALID_MINUTES_CONTENT"))
//                .andExpect(jsonPath("$.data.detail").value("highlight"));
//    }

//    @Test
//    @DisplayName("편집 마침은 본문 없이 호출하고 기록 번호와 기록 여부를 반환한다")
//    void saveEditHistory_success() throws Exception {
//        // given
//        given(contentService.saveEditHistory(10L, 1L)).willReturn(new EditHistoryDTO(3, true));

//        // when & then
//        mockMvc.perform(post("/api/meetings/10/minutes/revisions").header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.SUCCESS.getMessage()))
//                .andExpect(jsonPath("$.data.revisionNo").value(3))
//                .andExpect(jsonPath("$.data.historySaved").value(true));
//    }

//    @Test
//    @DisplayName("배포 성공 응답은 새 버전과 배포 시각과 배포자를 반환한다")
//    void publish_success() throws Exception {
//        // given
//        given(contentService.publish(10L, 1L, 4))
//                .willReturn(new PublishDTO(5, START_AT, new EditorDTO(100L, "홍길동")));

//        // when & then
//        mockMvc.perform(post("/api/meetings/10/minutes/publish").header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .contentType(MediaType.APPLICATION_JSON).content("{\"baseVersion\":4}"))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.SUCCESS.getMessage()))
//                .andExpect(jsonPath("$.data.version").value(5))
//                .andExpect(jsonPath("$.data.publishedAt").value("2026-12-15T14:00:00"))
//                .andExpect(jsonPath("$.data.publishedBy.name").value("홍길동"));
//    }

//    @Test
//    @DisplayName("배포에 기준 버전이 없으면 400, 호스트가 아니면 403, 배포된 회의록은 409를 반환한다")
//    void publish_errors() throws Exception {
//        // given
//        given(contentService.publish(10L, 2L, 4))
//                .willThrow(new MinutesException(MinutesErrorCode.MINUTES_PUBLISH_FORBIDDEN));
//        given(contentService.publish(10L, 1L, 5)).willThrow(new MinutesException(MinutesErrorCode.MINUTES_PUBLISHED));

//        // when & then
//        mockMvc.perform(post("/api/meetings/10/minutes/publish").header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
//                .andExpect(status().isBadRequest())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()));
//        mockMvc.perform(post("/api/meetings/10/minutes/publish").header(HttpHeaders.AUTHORIZATION, bearer(2L))
//                        .contentType(MediaType.APPLICATION_JSON).content("{\"baseVersion\":4}"))
//                .andExpect(status().isForbidden())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.code").value("MINUTES_PUBLISH_FORBIDDEN"));
//        mockMvc.perform(post("/api/meetings/10/minutes/publish").header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .contentType(MediaType.APPLICATION_JSON).content("{\"baseVersion\":5}"))
//                .andExpect(status().isConflict())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.code").value("MINUTES_PUBLISHED"));
//    }

//    @ParameterizedTest(name = "{0}")
//    @MethodSource("routes")
//    @DisplayName("유효한 토큰의 회원 ID를 서비스에 전달한다")
//    void route_tokenMemberId(Route route) throws Exception {
//        // given
//        String authorization = bearer(TOKEN_MEMBER_ID);

//        // when
//        mockMvc.perform(route.request().get().header(HttpHeaders.AUTHORIZATION, authorization))
//                .andExpect(status().is(route.success().value()));

//        // then
//        route.serviceCall().verifyCalled(contentService, revisionService, TOKEN_MEMBER_ID);
//        verifyNoMoreInteractions(contentService, revisionService);
//    }

//    @ParameterizedTest(name = "{0}")
//    @MethodSource("routes")
//    @DisplayName("유효한 토큰과 다른 X-Member-Id가 함께 오면 토큰의 회원 ID를 사용한다")
//    void route_tokenOverLegacyHeader(Route route) throws Exception {
//        // given
//        String authorization = bearer(TOKEN_MEMBER_ID);

//        // when
//        mockMvc.perform(route.request().get().header(HttpHeaders.AUTHORIZATION, authorization)
//                        .header(LEGACY_MEMBER_HEADER, LEGACY_HEADER_MEMBER_ID))
//                .andExpect(status().is(route.success().value()));

//        // then
//        route.serviceCall().verifyCalled(contentService, revisionService, TOKEN_MEMBER_ID);
//        verifyNoMoreInteractions(contentService, revisionService);
//    }

//    @ParameterizedTest(name = "{0}")
//    @MethodSource("routes")
//    @DisplayName("X-Member-Id만 있고 토큰이 없으면 서비스 호출 없이 401 UNAUTHORIZED를 반환한다")
//    void route_legacyHeaderOnly(Route route) throws Exception {
//        // given & when & then
//        mockMvc.perform(route.request().get().header(LEGACY_MEMBER_HEADER, LEGACY_HEADER_MEMBER_ID))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.status").value(HttpStatus.UNAUTHORIZED.value()))
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
//        verifyNoInteractions(contentService, revisionService);
//    }

//    @ParameterizedTest(name = "{0}")
//    @MethodSource("routes")
//    @DisplayName("잘못된 토큰은 X-Member-Id가 있어도 서비스 호출 없이 401 INVALID_TOKEN을 반환한다")
//    void route_invalidToken(Route route) throws Exception {
//        // given & when & then
//        mockMvc.perform(route.request().get().header(HttpHeaders.AUTHORIZATION, INVALID_BEARER)
//                        .header(LEGACY_MEMBER_HEADER, LEGACY_HEADER_MEMBER_ID))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.code").value("INVALID_TOKEN"));
//        verifyNoInteractions(contentService, revisionService);
//    }

//    @ParameterizedTest(name = "{0}")
//    @MethodSource("routes")
//    @DisplayName("만료된 토큰은 X-Member-Id가 있어도 서비스 호출 없이 401 TOKEN_EXPIRED를 반환한다")
//    void route_expiredToken(Route route) throws Exception {
//        // given
//        String authorization = expiredBearer(TOKEN_MEMBER_ID);

//        // when & then
//        mockMvc.perform(route.request().get().header(HttpHeaders.AUTHORIZATION, authorization)
//                        .header(LEGACY_MEMBER_HEADER, LEGACY_HEADER_MEMBER_ID))
//                .andExpect(status().isUnauthorized())
//                .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                .andExpect(jsonPath("$.data.code").value("TOKEN_EXPIRED"));
//        verifyNoInteractions(contentService, revisionService);
//    }

//    static Stream<Route> routes() {
//        return Stream.of(
//                new Route("문서 저장", () -> patch("/api/meetings/10/minutes")
//                        .contentType(MediaType.APPLICATION_JSON).content(SAVE_BODY), HttpStatus.OK,
//                        (content, revision, memberId) -> verify(content)
//                                .updateContent(eq(10L), eq(memberId), eq(0), any())),
//                new Route("히스토리 목록", () -> get("/api/meetings/10/minutes/revisions"), HttpStatus.OK,
//                        (content, revision, memberId) -> verify(revision).findRevisions(10L, memberId, null, 30)),
//                new Route("기록 상세", () -> get("/api/meetings/10/minutes/revisions/2"), HttpStatus.OK,
//                        (content, revision, memberId) -> verify(revision).findRevision(10L, memberId, 2, null)),
//                new Route("편집 마침", () -> post("/api/meetings/10/minutes/revisions"), HttpStatus.OK,
//                        (content, revision, memberId) -> verify(content).saveEditHistory(10L, memberId)),
//                new Route("배포", () -> post("/api/meetings/10/minutes/publish")
//                        .contentType(MediaType.APPLICATION_JSON).content(BASE_VERSION_BODY), HttpStatus.OK,
//                        (content, revision, memberId) -> verify(content).publish(10L, memberId, 4)),
//                new Route("되돌리기", () -> post("/api/meetings/10/minutes/revisions/2/restore")
//                        .contentType(MediaType.APPLICATION_JSON).content(BASE_VERSION_BODY), HttpStatus.OK,
//                        (content, revision, memberId) -> verify(content).restore(10L, memberId, 2, 4)));
//    }

//    private String bearer(Long memberId) {
//        return JwtTokenProvider.BEARER_PREFIX + tokenProvider.createAccessToken(memberId);
//    }

//    private String expiredBearer(Long memberId) {
//        // 음수 유효 시간으로 발급 시점에 이미 만료된 토큰을 만들어 대기 없이 만료 응답을 확인한다.
//        JwtTokenProvider expiredTokenProvider = new JwtTokenProvider(jwtSecret, EXPIRED_TOKEN_LIFETIME_MILLIS);
//        return JwtTokenProvider.BEARER_PREFIX + expiredTokenProvider.createAccessToken(memberId);
//    }

//    private record Route(String name, Supplier<MockHttpServletRequestBuilder> request, HttpStatus success,
//            ServiceCall serviceCall) {

//        @Override
//        public String toString() {
//            return name;
//        }
//    }

//    @FunctionalInterface
//    private interface ServiceCall {

//        void verifyCalled(MinutesContentService contentService, MinutesRevisionService revisionService,
//                Long memberId);
//    }
//}
