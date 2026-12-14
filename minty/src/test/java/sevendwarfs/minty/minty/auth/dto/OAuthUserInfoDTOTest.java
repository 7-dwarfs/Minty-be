package sevendwarfs.minty.minty.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import sevendwarfs.minty.minty.member.entity.AuthProvider;

class OAuthUserInfoDTOTest {

    @Test
    @DisplayName("GitHub 숫자 ID와 별도로 조회한 이메일을 포함해 가입 정보 다섯 항목을 매핑한다")
    void mapsGitHubUser() {
        // given
        Map<String, Object> attributes = Map.of(
            "id", 3000000000L, "login", "minty", "name", "홍길동", "avatar_url", "https://example.org/avatar"
        );

        // when
        OAuthUserInfoDTO user = OAuthUserInfoDTO.fromGitHub(attributes, "minty@example.org");

        // then
        assertThat(user.getProvider()).isEqualTo(AuthProvider.GITHUB);
        assertThat(user.getProviderId()).isEqualTo("3000000000");
        assertThat(user.getName()).isEqualTo("홍길동");
        assertThat(user.getEmail()).isEqualTo("minty@example.org");
        assertThat(user.getProfileImageUrl()).isEqualTo("https://example.org/avatar");
    }

    @Test
    @DisplayName("GitHub ID가 없으면 로그인명으로 대체하지 않고 거부한다")
    void rejectsMissingId() {
        // given
        Map<String, Object> attributes = Map.of("login", "minty");

        // when
        var result = catchThrowable(
            () -> OAuthUserInfoDTO.fromGitHub(attributes, null)
        );

        // then
        assertThat(result).isInstanceOf(IllegalArgumentException.class);
    }
}
