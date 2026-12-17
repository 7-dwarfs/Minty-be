package sevendwarfs.minty.minty.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.auth.service.GitHubWithdrawalService.WithdrawalException;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.member.service.MemberService;

class GitHubWithdrawalServiceTest {
    private MemberRepository members;
    private MemberService memberService;
    private GitHubWithdrawalService withdrawal;

    @BeforeEach
    void setUp() {
        members = mock(MemberRepository.class);
        memberService = mock(MemberService.class);
        ClientRegistrationRepository registrations = mock(ClientRegistrationRepository.class);
        when(registrations.findByRegistrationId("github")).thenReturn(mock(ClientRegistration.class));
        withdrawal = new GitHubWithdrawalService(registrations, members, memberService);
    }

    @Test
    void rejectsUnknownStateBeforeGitHubOrMemberAccess() {
        WithdrawalException exception = assertThrows(WithdrawalException.class,
            () -> withdrawal.complete("wd_invalid", "code", null));
        assertEquals("INVALID_STATE", exception.getMessage());
        verifyNoInteractions(members, memberService);
    }

    @Test
    void rejectsUnauthenticatedStart() {
        WithdrawalException exception = assertThrows(WithdrawalException.class, () -> withdrawal.start(null));
        assertEquals("UNAUTHORIZED", exception.getMessage());
        verifyNoInteractions(members, memberService);
    }

    @Test
    void createsAuthorizationUrlForGitHubMember() {
        ClientRegistrationRepository registrations = mock(ClientRegistrationRepository.class);
        ClientRegistration registration = ClientRegistration.withRegistrationId("github")
            .clientId("client").clientSecret("secret")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .authorizationUri("https://github.com/login/oauth/authorize")
            .tokenUri("https://github.com/login/oauth/access_token")
            .userInfoUri("https://api.github.com/user")
            .userNameAttributeName("id")
            .redirectUri("http://localhost:8080/login/oauth2/code/github").build();
        when(registrations.findByRegistrationId("github")).thenReturn(registration);
        Member member = Member.builder().provider(AuthProvider.GITHUB).providerId("123")
            .name("tester").build();
        when(members.findById(1L)).thenReturn(Optional.of(member));
        GitHubWithdrawalService service = new GitHubWithdrawalService(registrations, members, memberService);
        assertTrue(service.start(1L).toString().contains("state=wd_"));
    }
}
