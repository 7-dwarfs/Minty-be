package sevendwarfs.minty.minty.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:github_login;MODE=MySQL",
    "frontend.origin=http://localhost:5173"
})
@ActiveProfiles("test")
class GitHubOAuthLoginIntegrationTest {

    private static HttpServer github;

    @Autowired
    private MemberRepository members;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvc mvc;

    @DynamicPropertySource
    static void configureGitHub(DynamicPropertyRegistry properties) throws IOException {
        github = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        github.createContext("/token", exchange -> respond(exchange, """
            {"access_token":"test-access","token_type":"bearer","scope":"read:user,user:email"}
            """));
        github.createContext("/user", exchange -> respond(exchange, """
            {"id":501,"name":"민트","avatar_url":"https://example.org/avatar"}
            """));
        github.createContext("/user/emails", exchange -> respond(exchange, """
            [{"email":"minty@example.org","primary":true,"verified":true}]
            """));
        github.start();

        String base = "http://127.0.0.1:" + github.getAddress().getPort();
        String client = "spring.security.oauth2.client.registration.github.";
        properties.add(client + "client-id", () -> "test-client");
        properties.add(client + "client-secret", () -> "test-secret");
        properties.add(client + "scope", () -> "read:user,user:email");
        properties.add(client + "redirect-uri", () -> "{baseUrl}/login/oauth2/code/{registrationId}");
        String provider = "spring.security.oauth2.client.provider.github.";
        properties.add(provider + "authorization-uri", () -> base + "/authorize");
        properties.add(provider + "token-uri", () -> base + "/token");
        properties.add(provider + "user-info-uri", () -> base + "/user");
    }

    @AfterAll
    static void stopGitHub() {
        github.stop(0);
    }

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @DisplayName("GitHub 인증 콜백으로 회원을 저장하고 재로그인해도 같은 회원으로 인증한다")
    void authenticatesThroughSecurityFilters() throws Exception {
        // given
        long before = members.count();

        // when
        login("first");
        String token = login("second");

        // then
        var member = members.findByProviderAndProviderId(AuthProvider.GITHUB, "501").orElseThrow();
        assertThat(member.getEmail()).isEqualTo("minty@example.org");
        assertThat(member.isProfileCompleted()).isFalse();
        assertThat(members.count()).isEqualTo(before + 1);
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(200))
            .andExpect(jsonPath("$.data.id").value(member.getId()))
            .andExpect(jsonPath("$.data.name").value("민트"))
            .andExpect(jsonPath("$.data.profileCompleted").value(false));
    }

    @Test
    @DisplayName("요청과 다른 state로 돌아온 콜백은 인증과 회원 등록을 거부한다")
    void rejectsInvalidState() throws Exception {
        // given
        long before = members.count();
        var session = new MockHttpSession();
        startLogin(session);

        // when
        var result = mvc.perform(get("/login/oauth2/code/github").session(session)
            .param("code", "unused").param("state", "invalid"));

        // then
        result.andExpect(status().isOk()).andExpect(unauthenticated());
        assertThat(result.andReturn().getResponse().getContentAsString()).contains("MINTY_OAUTH_FAILURE");
        assertThat(members.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("프론트엔드의 Bearer 요청에 필요한 CORS 사전 요청을 허용한다")
    void allowsFrontendBearerPreflight() throws Exception {
        // when
        var response = mvc.perform(options("/api/users/me")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization"))
            .andExpect(status().isOk()).andReturn().getResponse();

        // then
        assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("http://localhost:5173");
        assertThat(response.getHeader("Access-Control-Allow-Headers")).contains("authorization");
    }

    @Test
    @DisplayName("인증 없이 보호된 API를 호출하면 공통 형식의 401을 반환한다")
    void protectedApiWithoutTokenReturnsUnauthorized() throws Exception {
        // when
        var response = mvc.perform(get("/api/users/me"))
            .andExpect(status().isUnauthorized()).andReturn().getResponse();

        // then
        assertThat(response.getContentAsString()).contains("\"status\":401");
        assertThat(response.getContentAsString()).contains("\"code\":\"UNAUTHORIZED\"");
    }

    @Test
    @DisplayName("토큰의 회원이 존재하지 않으면 내 정보 조회를 거부한다")
    void rejectsMissingMember() throws Exception {
        // given
        String token = jwtTokenProvider.createAccessToken(Long.MAX_VALUE);

        // when
        var result = mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    private String login(String code) throws Exception {
        var session = new MockHttpSession();
        String state = startLogin(session);
        var result = mvc.perform(get("/login/oauth2/code/github").session(session)
                .param("code", code).param("state", state))
            .andExpect(status().isOk())
            .andExpect(authenticated().withAuthentication(authentication -> {
                assertThat(authentication).isInstanceOf(OAuth2AuthenticationToken.class);
                assertThat(authentication.getPrincipal()).isInstanceOfSatisfying(AuthService.GitHubOAuth2User.class,
                    user -> assertThat(user.getMemberId()).isEqualTo(
                        members.findByProviderAndProviderId(AuthProvider.GITHUB, "501").orElseThrow().getId()));
            })).andReturn();

        String html = result.getResponse().getContentAsString();
        assertThat(result.getResponse().getContentType()).startsWith("text/html");
        assertThat(html).contains("window.opener.postMessage(");
        assertThat(html).contains("profileCompleted:false");
        assertThat(html).contains("'http://localhost:5173'");
        assertThat(result.getResponse().getRedirectedUrl()).isNull();
        var matcher = Pattern.compile("accessToken:'([^']+)'").matcher(html);
        assertThat(matcher.find()).isTrue();
        String accessToken = matcher.group(1);
        assertThat(accessToken).isNotBlank();
        var claims = jwtTokenProvider.parseClaims(accessToken);
        jwtTokenProvider.validateClaims(claims);
        assertThat(jwtTokenProvider.getMemberId(claims)).isEqualTo(
            members.findByProviderAndProviderId(AuthProvider.GITHUB, "501").orElseThrow().getId());
        return accessToken;
    }

    private String startLogin(MockHttpSession session) throws Exception {
        String redirect = mvc.perform(get("/oauth2/authorization/github").session(session))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertThat(redirect).startsWith("http://127.0.0.1:" + github.getAddress().getPort() + "/authorize?");
        var params = UriComponentsBuilder.fromUriString(redirect).build().getQueryParams();
        assertThat(params.getFirst("client_id")).isEqualTo("test-client");
        assertThat(UriUtils.decode(params.getFirst("redirect_uri"), StandardCharsets.UTF_8))
            .isEqualTo("http://localhost/login/oauth2/code/github");
        assertThat(UriUtils.decode(params.getFirst("scope"), StandardCharsets.UTF_8).split(" "))
            .containsExactlyInAnyOrder("read:user", "user:email");
        assertThat(params.getFirst("state")).isNotBlank();
        return UriUtils.decode(params.getFirst("state"), StandardCharsets.UTF_8);
    }

    private static void respond(HttpExchange exchange, String json) throws IOException {
        try (exchange) {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }
}
