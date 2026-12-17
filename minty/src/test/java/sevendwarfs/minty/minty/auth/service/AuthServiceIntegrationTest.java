package sevendwarfs.minty.minty.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.test.context.ActiveProfiles;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

// loadUser가 테스트 트랜잭션을 중단하므로 별도의 인메모리 DB를 사용합니다.
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:auth_registration;MODE=MySQL")
@ActiveProfiles("test")
class AuthServiceIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private MemberRepository members;

    @Autowired
    private JdbcTemplate jdbc;

    private HttpServer github;
    private OAuth2UserRequest request;

    @BeforeEach
    void setUp() throws IOException {
        github = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        github.createContext("/user/emails", exchange -> respond(exchange, """
            [{"email":"minty@example.org","verified":true,"primary":true}]
            """));
        github.start();
        String baseUrl = "http://127.0.0.1:" + github.getAddress().getPort();
        var registration = ClientRegistration.withRegistrationId("github")
            .clientId("test")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri(baseUrl + "/callback")
            .authorizationUri(baseUrl + "/authorize")
            .tokenUri(baseUrl + "/token")
            .userInfoUri(baseUrl + "/user")
            .userNameAttributeName("id")
            .build();
        request = new OAuth2UserRequest(registration,
            new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "test-token", null, null));
    }

    @AfterEach
    void stopServer() {
        github.stop(0);
    }

    @Test
    @DisplayName("첫 로그인에 회원을 저장하고 재로그인해도 동일한 회원과 편집한 프로필을 유지한다")
    void registersOnce() {
        // given
        mockProfile(101);
        long before = members.count();

        // when
        var first = login();
        var saved = members.findById(first.getMemberId()).orElseThrow();
        jdbc.update("UPDATE members SET name = ? WHERE id = ?", "수정한 이름", saved.getId());
        var second = login();

        // then
        assertThat(saved.getProvider()).isEqualTo(AuthProvider.GITHUB);
        assertThat(saved.getProviderId()).isEqualTo("101");
        assertThat(saved.getName()).isEqualTo("민트");
        assertThat(saved.getEmail()).isEqualTo("minty@example.org");
        assertThat(saved.getProfileImageUrl()).isEqualTo("https://example.org/avatar");
        assertThat(saved.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(saved.getWithdrawnAt()).isNull();
        assertThat(saved.isProfileCompleted()).isFalse();
        assertThat(second.getMemberId()).isEqualTo(saved.getId());
        assertThat(members.findById(saved.getId()).orElseThrow().getName()).isEqualTo("수정한 이름");
        assertThat(members.count()).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("탈퇴 후 같은 OAuth 계정으로 로그인하면 기존 회원을 재활성화하고 회원 정보를 유지한다")
    void reactivatesExistingMemberAfterWithdrawal() {
        // given
        mockProfile(102);
        Long oldId = login().getMemberId();
        jdbc.update("""
            UPDATE members SET status = 'WITHDRAWN', withdrawn_at = CURRENT_TIMESTAMP,
                phone = '01012345678', nickname = '민트별명', job_title = '개발자', profile_completed = TRUE
            WHERE id = ?
            """, oldId);

        // when
        var rejoined = login();

        // then
        var member = members.findById(oldId).orElseThrow();
        assertThat(rejoined.getMemberId()).isEqualTo(oldId);
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(member.getWithdrawnAt()).isNull();
        assertThat(member.getProviderId()).isEqualTo("102");
        assertThat(member.getName()).isEqualTo("민트");
        assertThat(member.getEmail()).isEqualTo("minty@example.org");
        assertThat(member.getProfileImageUrl()).isEqualTo("https://example.org/avatar");
        assertThat(member.getPhone()).isEqualTo("01012345678");
        assertThat(member.getNickname()).isEqualTo("민트별명");
        assertThat(member.getJobTitle()).isEqualTo("개발자");
        assertThat(member.isProfileCompleted()).isTrue();
    }

    @Test
    @DisplayName("탈퇴 시각만 기록된 계정은 로그인을 차단하고 중복 가입시키지 않는다")
    void blocksWithdrawnAccount() {
        // given
        mockProfile(103);
        Long id = login().getMemberId();
        jdbc.update("UPDATE members SET withdrawn_at = CURRENT_TIMESTAMP WHERE id = ?", id);
        long before = members.count();

        // when
        var error = catchThrowable(this::login);

        // then
        assertThat(error).isInstanceOfSatisfying(OAuth2AuthenticationException.class,
            failure -> assertThat(failure.getError().getErrorCode()).isEqualTo("access_denied"));
        assertThat(members.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("GitHub 프로필에서 ID가 누락되면 회원을 만들지 않고 인증 실패로 처리한다")
    void rejectsMissingGitHubId() {
        // given
        github.createContext("/user", exchange -> respond(exchange, "{\"login\":\"minty\"}"));
        long before = members.count();

        // when
        var error = catchThrowable(this::login);

        // then
        assertThat(error).isInstanceOfSatisfying(OAuth2AuthenticationException.class,
            failure -> assertThat(failure.getError().getErrorCode()).isEqualTo("invalid_user_info_response"));
        assertThat(members.count()).isEqualTo(before);
    }

    private AuthService.GitHubOAuth2User login() {
        return (AuthService.GitHubOAuth2User) authService.loadUser(request);
    }

    private void mockProfile(int id) {
        github.createContext("/user", exchange -> respond(exchange, """
            {"id":%d,"name":"민트","avatar_url":"https://example.org/avatar"}
            """.formatted(id)));
    }

    private void respond(HttpExchange exchange, String json) throws IOException {
        try (exchange) {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }
}
