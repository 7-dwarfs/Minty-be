package sevendwarfs.minty.minty.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.client.RestClient;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

class AuthServiceTest {

    private final MemberRepository members = mock(MemberRepository.class);
    private AuthService service;
    private OAuth2UserRequest request;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var registration = ClientRegistration.withRegistrationId("github")
            .clientId("test")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://example.org/callback")
            .authorizationUri("https://example.org/authorize")
            .tokenUri("https://example.org/token")
            .userInfoUri("https://example.org/user")
            .userNameAttributeName("id")
            .build();
        request = new OAuth2UserRequest(registration,
            new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "test-token", null, null));
        var delegate = mock(DefaultOAuth2UserService.class);
        when(delegate.loadUser(request)).thenReturn(new DefaultOAuth2User(
            Set.of(new SimpleGrantedAuthority("ROLE_USER")),
            Map.of("id", 42, "name", "민트", "avatar_url", "https://example.org/avatar"), "id"));
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        service = new AuthService(members, delegate, builder.build());
    }

    @Test
    @DisplayName("GitHub가 아닌 제공자의 로그인을 거부한다")
    void rejectsUnsupportedProvider() {
        var registration = ClientRegistration.withClientRegistration(request.getClientRegistration())
            .registrationId("google")
            .build();
        var otherRequest = new OAuth2UserRequest(registration, request.getAccessToken());

        var error = catchThrowable(() -> service.loadUser(otherRequest));

        assertThat(error).isInstanceOfSatisfying(OAuth2AuthenticationException.class,
            exception -> assertThat(exception.getError().getErrorCode()).isEqualTo("unsupported_provider"));
        verifyNoInteractions(members);
        server.verify();
    }

    @Test
    @DisplayName("프로필에 공개 이메일이 없어도 인증된 기본 이메일을 가져온다")
    void findsPrivateEmail() {
        // given
        when(members.saveAndFlush(any(Member.class))).thenAnswer(call -> call.getArgument(0));
        server.expect(requestTo("https://example.org/user/emails?per_page=100"))
            .andExpect(header("Authorization", "Bearer test-token"))
            .andRespond(withSuccess("""
                [
                  {"email":"other@example.org","primary":false,"verified":true},
                  {"email":"main@example.org","primary":true,"verified":true,"visibility":"private"}
                ]
                """, MediaType.APPLICATION_JSON));

        // when
        var user = (AuthService.GitHubOAuth2User) service.loadUser(request);

        // then
        server.verify();
        assertThat(user.getUserInfo().getProviderId()).isEqualTo("42");
        assertThat(user.getUserInfo().getName()).isEqualTo("민트");
        assertThat(user.getUserInfo().getEmail()).isEqualTo("main@example.org");
        var saved = ArgumentCaptor.forClass(Member.class);
        verify(members).saveAndFlush(saved.capture());
        Member member = saved.getValue();
        assertThat(member.getProvider()).isEqualTo(AuthProvider.GITHUB);
        assertThat(member.getProviderId()).isEqualTo("42");
        assertThat(member.getName()).isEqualTo("민트");
        assertThat(member.getEmail()).isEqualTo("main@example.org");
        assertThat(member.getProfileImageUrl()).isEqualTo("https://example.org/avatar");
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(member.isProfileCompleted()).isFalse();
    }

    @Test
    @DisplayName("인증되지 않은 기본 이메일은 가입 정보에서 제외한다")
    void ignoresUnverifiedEmail() {
        // given
        when(members.saveAndFlush(any(Member.class))).thenAnswer(call -> call.getArgument(0));
        server.expect(requestTo("https://example.org/user/emails?per_page=100"))
            .andRespond(withSuccess("""
                [{"email":"pending@example.org","primary":true,"verified":false}]
                """, MediaType.APPLICATION_JSON));

        // when
        var user = (AuthService.GitHubOAuth2User) service.loadUser(request);

        // then
        assertThat(user.getUserInfo().getEmail()).isNull();
    }

    @Test
    @DisplayName("이메일 API 장애를 인증 실패로 처리한다")
    void rejectsEmailApiFailure() {
        // given
        server.expect(requestTo("https://example.org/user/emails?per_page=100")).andRespond(withServerError());

        // when
        var error = catchThrowable(() -> service.loadUser(request));

        // then
        assertThat(error).isInstanceOf(OAuth2AuthenticationException.class);
        verifyNoInteractions(members);
    }

    @Test
    @DisplayName("기존 활성 회원은 다시 저장하지 않고 회원 ID와 프로필 완료 상태를 유지한다")
    void keepsExistingProfile() {
        // given
        expectEmptyEmails();
        Member existing = mock(Member.class);
        when(existing.getStatus()).thenReturn(MemberStatus.ACTIVE);
        when(existing.getId()).thenReturn(17L);
        when(existing.isProfileCompleted()).thenReturn(true);
        when(members.findByProviderAndProviderId(AuthProvider.GITHUB, "42")).thenReturn(Optional.of(existing));

        // when
        var user = (AuthService.GitHubOAuth2User) service.loadUser(request);

        // then
        assertThat(user.getMemberId()).isEqualTo(17L);
        assertThat(user.isProfileCompleted()).isTrue();
        verify(members, never()).saveAndFlush(any(Member.class));
    }

    @Test
    @DisplayName("탈퇴 회원은 기존 계정을 재활성화하고 로그인한다")
    void reactivatesWithdrawnMember() {
        // given
        expectEmptyEmails();
        Member withdrawn = mock(Member.class);
        when(withdrawn.getStatus()).thenReturn(MemberStatus.WITHDRAWN, MemberStatus.ACTIVE);
        when(withdrawn.getId()).thenReturn(17L);
        when(members.findByProviderAndProviderId(AuthProvider.GITHUB, "42")).thenReturn(Optional.of(withdrawn));
        when(members.saveAndFlush(withdrawn)).thenReturn(withdrawn);

        // when
        var user = (AuthService.GitHubOAuth2User) service.loadUser(request);

        // then
        assertThat(user.getMemberId()).isEqualTo(17L);
        assertThat(user.isProfileCompleted()).isFalse();
        verify(withdrawn).reactivate("민트", null, "https://example.org/avatar");
        verify(members).saveAndFlush(withdrawn);
    }

    @Test
    @DisplayName("상태가 ACTIVE여도 탈퇴 시각이 기록된 회원은 인증하지 않는다")
    void rejectsMemberWithWithdrawalTime() {
        // given
        expectEmptyEmails();
        Member member = mock(Member.class);
        when(member.getStatus()).thenReturn(MemberStatus.ACTIVE);
        when(member.getWithdrawnAt()).thenReturn(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(members.findByProviderAndProviderId(AuthProvider.GITHUB, "42")).thenReturn(Optional.of(member));

        // when
        var error = catchThrowable(() -> service.loadUser(request));

        // then
        assertThat(error).isInstanceOf(OAuth2AuthenticationException.class);
        verify(members, never()).saveAndFlush(any(Member.class));
    }

    @Test
    @DisplayName("동시 가입 요청이 먼저 저장한 회원을 다시 조회한다")
    void recoversConcurrentRegistration() {
        // given
        expectEmptyEmails();
        Member existing = mock(Member.class);
        when(existing.getStatus()).thenReturn(MemberStatus.ACTIVE);
        when(existing.getId()).thenReturn(19L);
        when(members.findByProviderAndProviderId(AuthProvider.GITHUB, "42"))
            .thenReturn(Optional.empty()).thenReturn(Optional.of(existing));
        when(members.saveAndFlush(any(Member.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        // when
        var user = (AuthService.GitHubOAuth2User) service.loadUser(request);

        // then
        assertThat(user.getMemberId()).isEqualTo(19L);
    }

    @Test
    @DisplayName("회원 저장 트랜잭션을 시작하지 못하면 인증 서버 오류로 처리한다")
    void handlesTransactionFailure() {
        // given
        expectEmptyEmails();
        when(members.saveAndFlush(any(Member.class))).thenThrow(new CannotCreateTransactionException("DB"));

        // when
        var error = catchThrowable(() -> service.loadUser(request));

        // then
        assertThat(error).isInstanceOfSatisfying(OAuth2AuthenticationException.class,
            failure -> assertThat(failure.getError().getErrorCode()).isEqualTo("server_error"));
    }

    @Test
    @DisplayName("저장 제약 위반 후 동일 회원이 조회되지 않으면 인증을 중단한다")
    void rejectsUnrelatedConstraintViolation() {
        // given
        expectEmptyEmails();
        when(members.saveAndFlush(any(Member.class))).thenThrow(new DataIntegrityViolationException("constraint"));

        // when
        var error = catchThrowable(() -> service.loadUser(request));

        // then
        assertThat(error).isInstanceOfSatisfying(OAuth2AuthenticationException.class,
            failure -> assertThat(failure.getError().getErrorCode()).isEqualTo("server_error"));
    }

    private void expectEmptyEmails() {
        server.expect(requestTo("https://example.org/user/emails?per_page=100"))
            .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
    }
}
