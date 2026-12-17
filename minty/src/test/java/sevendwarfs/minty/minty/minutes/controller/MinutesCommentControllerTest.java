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
//import sevendwarfs.minty.minty.minutes.exception.MinutesErrorCode;
//import sevendwarfs.minty.minty.minutes.exception.MinutesException;
//import sevendwarfs.minty.minty.minutes.service.MinutesCommentService;

//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.eq;
//import static org.mockito.Mockito.doThrow;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.mockito.Mockito.verifyNoMoreInteractions;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//@SpringBootTest
//@ActiveProfiles("test")
//@AutoConfigureMockMvc
//class MinutesCommentControllerTest {

//    private static final Long TOKEN_MEMBER_ID = 7L;
//    private static final Long LEGACY_HEADER_MEMBER_ID = 99L;
//    private static final String LEGACY_MEMBER_HEADER = "X-Member-Id";
//    private static final String INVALID_BEARER = JwtTokenProvider.BEARER_PREFIX + "invalid-token";
//    private static final long EXPIRED_TOKEN_LIFETIME_MILLIS = -60_000L;
//    private static final String COMMENT_BODY = """
//            {"baseVersion":0,"content":{"type":"doc","content":[{"type":"paragraph"}]},
//            "anchorId":"11111111-1111-4111-8111-111111111111","body":"의견"}
//            """;
//    private static final String REPLY_BODY = "{\"body\":\"답글\"}";

//    @Autowired
//    private MockMvc mockMvc;
//    @Autowired
//    private JwtTokenProvider tokenProvider;
//    @Value("${jwt.secret}")
//    private String jwtSecret;
//    @MockitoBean
//    private MinutesCommentService commentService;

//    @Test
//    @DisplayName("의견 삭제는 본문 없는 204를 반환한다")
//    void deleteComment_noContent() throws Exception {
//        // given & when & then
//        mockMvc.perform(delete("/api/meetings/10/minutes/comments/20").header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().isNoContent()).andExpect(content().string(""));
//        verify(commentService).deleteComment(10L, 1L, 20L);
//    }

//    @Test
//    @DisplayName("남이 쓴 의견 삭제 실패는 공통 실패 응답 형식으로 403을 반환한다")
//    void deleteComment_forbidden() throws Exception {
//        // given
//        doThrow(new MinutesException(MinutesErrorCode.MINUTES_COMMENT_FORBIDDEN))
//                .when(commentService).deleteComment(10L, 1L, 20L);

//        // when & then
//        mockMvc.perform(delete("/api/meetings/10/minutes/comments/20").header(HttpHeaders.AUTHORIZATION, bearer(1L)))
//                .andExpect(status().isForbidden())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_COMMENT_FORBIDDEN"));
//    }

//    @Test
//    @DisplayName("공백 의견은 서비스에 전달하기 전에 400으로 거절한다")
//    void createComment_blankBody() throws Exception {
//        // given & when & then
//        mockMvc.perform(post("/api/meetings/10/minutes/comments").header(HttpHeaders.AUTHORIZATION, bearer(1L))
//                        .contentType(MediaType.APPLICATION_JSON).content("""
//                                {"baseVersion":0,"content":{"type":"doc","content":[{"type":"paragraph"}]},
//                                "anchorId":"11111111-1111-4111-8111-111111111111","body":" "}
//                                """))
//                .andExpect(status().isBadRequest())
//                .andExpect(jsonPath("$.data.detail[0]").value("body"));
//        verifyNoInteractions(commentService);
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
//        route.serviceCall().verifyCalled(commentService, TOKEN_MEMBER_ID);
//        verifyNoMoreInteractions(commentService);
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
//        route.serviceCall().verifyCalled(commentService, TOKEN_MEMBER_ID);
//        verifyNoMoreInteractions(commentService);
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
//        verifyNoInteractions(commentService);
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
//        verifyNoInteractions(commentService);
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
//        verifyNoInteractions(commentService);
//    }

//    static Stream<Route> routes() {
//        return Stream.of(
//                new Route("의견 목록", () -> get("/api/meetings/10/minutes/comments"), HttpStatus.OK,
//                        (service, memberId) -> verify(service).findComments(10L, memberId)),
//                new Route("의견 등록", () -> post("/api/meetings/10/minutes/comments")
//                        .contentType(MediaType.APPLICATION_JSON).content(COMMENT_BODY), HttpStatus.CREATED,
//                        (service, memberId) -> verify(service).createComment(eq(10L), eq(memberId), any())),
//                new Route("답글 등록", () -> post("/api/meetings/10/minutes/comments/20/replies")
//                        .contentType(MediaType.APPLICATION_JSON).content(REPLY_BODY), HttpStatus.CREATED,
//                        (service, memberId) -> verify(service).createReply(10L, memberId, 20L, "답글")),
//                new Route("의견 삭제", () -> delete("/api/meetings/10/minutes/comments/20"), HttpStatus.NO_CONTENT,
//                        (service, memberId) -> verify(service).deleteComment(10L, memberId, 20L)));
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

//        void verifyCalled(MinutesCommentService commentService, Long memberId);
//    }
//}
