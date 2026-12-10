package sevendwarfs.minty.minty.common.dto;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("공통 응답은 숫자 상태 코드와 Generic 데이터 및 Enum의 메시지 문구로 직렬화된다")
    void serialize_genericData() {
        // given
        List<Map<String, Object>> data = List.of(Map.of("meetingId", 12, "title", "주간 회의"));
        ApiResponse<List<Map<String, Object>>> response = ApiResponse.of(HttpStatus.OK, data, ResponseMessage.SUCCESS);

        // when
        String json = jsonMapper.writeValueAsString(response);

        // then
        assertThat(jsonMapper.readTree(json)).isEqualTo(jsonMapper.readTree("""
                {
                  "status": 200,
                  "data": [{"meetingId": 12, "title": "주간 회의"}],
                  "message": "요청이 성공적으로 처리되었습니다."
                }
                """));
    }

    @Test
    @DisplayName("데이터가 없는 실패 응답도 data 필드를 null로 포함한다")
    void serialize_nullData() {
        // given
        ApiResponse<Void> response = ApiResponse.of(HttpStatus.BAD_REQUEST, null, ResponseMessage.FAILURE);

        // when
        String json = jsonMapper.writeValueAsString(response);

        // then
        assertThat(jsonMapper.readTree(json)).isEqualTo(jsonMapper.readTree("""
                {
                  "status": 400,
                  "data": null,
                  "message": "요청 처리에 실패했습니다."
                }
                """));
    }
}
