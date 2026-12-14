package sevendwarfs.minty.minty.auth.dto;

import java.io.Serializable;
import java.util.Map;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.AuthProvider;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class OAuthUserInfoDTO implements Serializable {

    private final AuthProvider provider;
    private final String providerId;
    private final String name;
    private final String email;
    private final String profileImageUrl;

    public static OAuthUserInfoDTO fromGitHub(Map<String, Object> attributes, String email) {
        // GitHub 로그인명은 변경될 수 있어 숫자 ID로 회원을 식별합니다.
        Object id = attributes.get("id");
        if (!(id instanceof Integer || id instanceof Long) || ((Number) id).longValue() <= 0) {
            throw new IllegalArgumentException("GitHub 사용자 ID가 유효하지 않습니다.");
        }

        return new OAuthUserInfoDTO(
            AuthProvider.GITHUB,
            id.toString(),
            (String) attributes.get("name"),
            email,
            (String) attributes.get("avatar_url")
        );
    }
}
