package sevendwarfs.minty.minty.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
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
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:github_login;MODE=MySQL")
@ActiveProfiles("test")
class GitHubOAuthLoginIntegrationTest {

    private static HttpServer github;

    @Autowired
    private MemberRepository members;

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
        login("second");

        // then
        var member = members.findByProviderAndProviderId(AuthProvider.GITHUB, "501").orElseThrow();
        assertThat(member.getEmail()).isEqualTo("minty@example.org");
        assertThat(member.isProfileCompleted()).isFalse();
        assertThat(members.count()).isEqualTo(before + 1);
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
        result.andExpect(unauthenticated());
        assertThat(members.count()).isEqualTo(before);
    }

    private void login(String code) throws Exception {
        var session = new MockHttpSession();
        String state = startLogin(session);
        mvc.perform(get("/login/oauth2/code/github").session(session).param("code", code).param("state", state))
            .andExpect(status().is3xxRedirection())
            .andExpect(authenticated().withAuthentication(authentication -> {
                assertThat(authentication).isInstanceOf(OAuth2AuthenticationToken.class);
                assertThat(authentication.getPrincipal()).isInstanceOfSatisfying(AuthService.GitHubOAuth2User.class,
                    user -> assertThat(user.getMemberId()).isEqualTo(
                        members.findByProviderAndProviderId(AuthProvider.GITHUB, "501").orElseThrow().getId()));
            }));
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
