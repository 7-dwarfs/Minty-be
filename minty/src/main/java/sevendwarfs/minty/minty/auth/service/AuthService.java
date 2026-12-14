package sevendwarfs.minty.minty.auth.service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import sevendwarfs.minty.minty.auth.dto.OAuthUserInfoDTO;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

/**
 * OAuth 로그인과 토큰 발급, 재발급 및 폐기를 처리합니다.
 */
@Service
@Transactional(readOnly = true)
public class AuthService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    private final MemberRepository memberRepository;
    private final DefaultOAuth2UserService userService;
    private final RestClient emailClient;

    @Autowired
    public AuthService(MemberRepository memberRepository) {
        this(memberRepository, new DefaultOAuth2UserService(), RestClient.create());
    }

    AuthService(MemberRepository memberRepository, DefaultOAuth2UserService userService, RestClient emailClient) {
        this.memberRepository = memberRepository;
        this.userService = userService;
        this.emailClient = emailClient;
    }

    @Override
    // GitHub 호출은 트랜잭션 밖에서 하고, 저장은 저장소의 독립적인 트랜잭션으로 처리합니다.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OAuth2User loadUser(OAuth2UserRequest request) {
        if (!"github".equals(request.getClientRegistration().getRegistrationId())) {
            throw new OAuth2AuthenticationException("unsupported_provider");
        }

        OAuth2User user;
        OAuthUserInfoDTO info;
        try {
            user = userService.loadUser(request);
            String email = findPrimaryEmail(request);
            info = OAuthUserInfoDTO.fromGitHub(user.getAttributes(), email);
        } catch (IllegalArgumentException | ClassCastException | RestClientException exception) {
            throw new OAuth2AuthenticationException("invalid_user_info_response");
        }

        try {
            Member member = memberRepository.findByProviderAndProviderId(info.getProvider(), info.getProviderId())
                .orElseGet(() -> registerMember(info));
            if (member.getStatus() == MemberStatus.WITHDRAWN) {
                member.reactivate(info.getName(), info.getEmail(), info.getProfileImageUrl());
                member = memberRepository.saveAndFlush(member);
            }
            if (member.getWithdrawnAt() != null || member.getStatus() != MemberStatus.ACTIVE) {
                throw new OAuth2AuthenticationException("access_denied");
            }
            return new GitHubOAuth2User(user, info, member);
        } catch (DataAccessException | TransactionException exception) {
            throw new OAuth2AuthenticationException("server_error");
        }
    }

    private Member registerMember(OAuthUserInfoDTO info) {
        Member member = Member.builder()
            .provider(info.getProvider())
            .providerId(info.getProviderId())
            .name(info.getName())
            .email(info.getEmail())
            .profileImageUrl(info.getProfileImageUrl())
            .build();

        try {
            return memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException exception) {
            // 동시 가입으로 다른 요청이 먼저 저장한 경우에만 그 회원을 사용합니다.
            return memberRepository.findByProviderAndProviderId(info.getProvider(), info.getProviderId())
                .orElseThrow(() -> exception);
        }
    }

    private String findPrimaryEmail(OAuth2UserRequest request) {
        String userUri = request.getClientRegistration().getProviderDetails().getUserInfoEndpoint().getUri();
        GitHubEmail[] emails = emailClient.get()
            .uri(userUri + "/emails?per_page=100")
            .headers(headers -> headers.setBearerAuth(request.getAccessToken().getTokenValue()))
            .retrieve()
            .body(GitHubEmail[].class);

        if (emails == null) {
            throw new OAuth2AuthenticationException("invalid_user_info_response");
        }

        return Arrays.stream(emails)
            .filter(item -> item != null && item.primary() && item.verified())
            .map(GitHubEmail::email)
            .filter(email -> email != null && !email.isBlank())
            .findFirst()
            .orElse(null);
    }

    private record GitHubEmail(String email, boolean primary, boolean verified) {
    }

    @Getter
    public static final class GitHubOAuth2User extends DefaultOAuth2User {

        private final OAuthUserInfoDTO userInfo;
        private final Long memberId;
        private final boolean profileCompleted;

        GitHubOAuth2User(OAuth2User user, OAuthUserInfoDTO info, Member member) {
            super(user.getAuthorities(), attributesWithEmail(user, info.getEmail()), "id");
            this.userInfo = info;
            this.memberId = member.getId();
            this.profileCompleted = member.isProfileCompleted();
        }

        private static Map<String, Object> attributesWithEmail(OAuth2User user, String email) {
            var attributes = new HashMap<>(user.getAttributes());
            attributes.put("email", email);
            return attributes;
        }
    }
}
