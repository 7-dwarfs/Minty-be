package sevendwarfs.minty.minty.common.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

class JwtSecurityErrorResponseTest {

    @Test
    @DisplayName("접근 권한 부족을 공통 응답 형식의 403으로 반환한다")
    void writesForbiddenResponse() throws Exception {
        // given
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        JwtSecurityErrorResponse.write(response, HttpStatus.FORBIDDEN, "ACCESS_DENIED");

        // then
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/json");
        assertThat(response.getContentAsString()).contains("\"status\":403");
        assertThat(response.getContentAsString()).contains("\"code\":\"ACCESS_DENIED\"");
        assertThat(response.getContentAsString()).contains("\"detail\":\"\"");
    }
}
