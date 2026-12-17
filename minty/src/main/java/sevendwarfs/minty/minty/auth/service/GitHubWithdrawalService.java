package sevendwarfs.minty.minty.auth.service;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.member.service.MemberService;

@Service
public class GitHubWithdrawalService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long STATE_LIFETIME_SECONDS = 300;
    private final Map<String, PendingWithdrawal> pending = new ConcurrentHashMap<>();
    private final ClientRegistration registration;
    private final MemberRepository memberRepository;
    private final MemberService memberService;
    private final RestClient github = RestClient.create();

    public GitHubWithdrawalService(ClientRegistrationRepository registrations, MemberRepository memberRepository,
                                   MemberService memberService) {
        this.registration = registrations.findByRegistrationId("github");
        this.memberRepository = memberRepository;
        this.memberService = memberService;
    }

    public URI start(Long memberId) {
        if (memberId == null) {
            throw new WithdrawalException("UNAUTHORIZED");
        }
        Member member = memberRepository.findById(memberId)
            .filter(found -> found.getStatus() == MemberStatus.ACTIVE && found.getWithdrawnAt() == null)
            .orElseThrow(() -> new WithdrawalException("MEMBER_NOT_FOUND"));
        if (member.getProvider() != AuthProvider.GITHUB) {
            throw new WithdrawalException("UNSUPPORTED_PROVIDER");
        }
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String state = "wd_" + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        pending.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(Instant.now()));
        pending.put(state, new PendingWithdrawal(memberId, Instant.now().plusSeconds(STATE_LIFETIME_SECONDS)));
        return UriComponentsBuilder.fromUriString(registration.getProviderDetails().getAuthorizationUri())
            .queryParam("client_id", registration.getClientId())
            .queryParam("redirect_uri", registration.getRedirectUri())
            .queryParam("scope", String.join(" ", registration.getScopes()))
            .queryParam("state", state).build().encode().toUri();
    }

    public boolean isWithdrawalState(String state) {
        return state != null && state.startsWith("wd_");
    }

    public void complete(String state, String code, String error) {
        PendingWithdrawal request = pending.remove(state);
        if (request == null || !request.expiresAt().isAfter(Instant.now())) {
            throw new WithdrawalException("INVALID_STATE");
        }
        if (error != null || code == null || code.isBlank()) {
            throw new WithdrawalException("OAUTH_CANCELLED");
        }
        try {
            LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("client_id", registration.getClientId());
            form.add("client_secret", registration.getClientSecret());
            form.add("code", code);
            form.add("redirect_uri", registration.getRedirectUri());
            form.add("state", state);
            TokenResponse exchanged = github.post().uri(registration.getProviderDetails().getTokenUri())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .header("Accept", "application/json").retrieve().body(TokenResponse.class);
            if (exchanged == null || exchanged.access_token() == null || exchanged.access_token().isBlank()) {
                throw new WithdrawalException("OAUTH_FAILED");
            }
            Map<?, ?> user = github.get().uri(registration.getProviderDetails().getUserInfoEndpoint().getUri())
                .headers(headers -> headers.setBearerAuth(exchanged.access_token()))
                .retrieve().body(Map.class);
            Member member = memberRepository.findById(request.memberId())
                .filter(found -> found.getStatus() == MemberStatus.ACTIVE && found.getWithdrawnAt() == null)
                .orElseThrow(() -> new WithdrawalException("MEMBER_NOT_FOUND"));
            if (user == null || !(user.get("id") instanceof Number githubId)
                || !member.getProviderId().equals(githubId.toString())) {
                throw new WithdrawalException("GITHUB_ACCOUNT_MISMATCH");
            }
            try {
                var revocation = github.method(HttpMethod.DELETE)
                    .uri("https://api.github.com/applications/{clientId}/grant", registration.getClientId())
                    .headers(headers -> headers.setBasicAuth(registration.getClientId(), registration.getClientSecret()))
                    .body(Map.of("access_token", exchanged.access_token()))
                    .retrieve().toBodilessEntity();
                if (revocation.getStatusCode() != HttpStatus.NO_CONTENT) {
                    throw new WithdrawalException("REVOCATION_FAILED");
                }
            } catch (WithdrawalException exception) {
                throw exception;
            } catch (Exception exception) {
                throw new WithdrawalException("REVOCATION_FAILED");
            }
            try {
                memberService.withdraw(request.memberId());
            } catch (Exception exception) {
                throw new WithdrawalException("WITHDRAWAL_FAILED");
            }
        } catch (WithdrawalException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new WithdrawalException("OAUTH_FAILED");
        }
    }

    private record PendingWithdrawal(Long memberId, Instant expiresAt) { }
    private record TokenResponse(String access_token) { }

    public static class WithdrawalException extends RuntimeException {
        public WithdrawalException(String code) { super(code); }
    }
}
