package sevendwarfs.minty.minty.meeting.service;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;
import sevendwarfs.minty.minty.meeting.controller.MeetingPlaceController;

class MeetingPlaceServiceTest {

    private static final String PLACE_PATH = "/api/meetings/places";
    private static final String NAVER_LOCAL_URL = "https://naverapihub.apigw.ntruss.com/search/v1/local";

    private MockRestServiceServer naverServer;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        RestClient.Builder clientBuilder = RestClient.builder();
        naverServer = MockRestServiceServer.bindTo(clientBuilder).build();
        MeetingPlaceService service = new MeetingPlaceService(clientBuilder, "test-id", "test-secret");
        mvc = MockMvcBuilders.standaloneSetup(new MeetingPlaceController(service)).build();
    }

    @Test
    @DisplayName("검색어를 인코딩해 네이버로 보내고 장소명, 주소, 좌표를 반환한다")
    void returnsPlaceCoordinates() throws Exception {
        // given
        String keyword = "서울+스터디룸 & 카페";
        String encoded = UriUtils.encode(keyword, StandardCharsets.UTF_8);
        naverServer.expect(requestTo(NAVER_LOCAL_URL + "?query=" + encoded + "&display=5"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("X-NCP-APIGW-API-KEY-ID", "test-id"))
            .andExpect(header("X-NCP-APIGW-API-KEY", "test-secret"))
            .andRespond(withSuccess("""
                {
                  "total": 3,
                  "items": [
                    {
                      "title": "<b>서울</b> &amp; 스터디룸",
                      "address": "서울 지번 주소",
                      "roadAddress": "서울 도로명 주소",
                      "mapx": "1269873882",
                      "mapy": "375666103"
                    },
                    {
                      "title": "다른 스터디룸",
                      "address": "서울 지번 주소",
                      "roadAddress": "",
                      "mapx": "127.01",
                      "mapy": "37.57"
                    },
                    {"title": "좌표 없는 장소", "address": "서울 지번 주소", "mapx": "", "mapy": ""}
                  ]
                }
                """, MediaType.APPLICATION_JSON));

        // when & then
        mvc.perform(get(PLACE_PATH).param("keyword", "  " + keyword + "  "))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(2))
            .andExpect(jsonPath("$.data[0].name").value("서울 & 스터디룸"))
            .andExpect(jsonPath("$.data[0].address").value("서울 도로명 주소"))
            .andExpect(jsonPath("$.data[0].latitude").value(37.5666103))
            .andExpect(jsonPath("$.data[0].longitude").value(126.9873882))
            .andExpect(jsonPath("$.data[1].address").value("서울 지번 주소"))
            .andExpect(jsonPath("$.data[1].latitude").value(37.57))
            .andExpect(jsonPath("$.data[1].longitude").value(127.01));
        naverServer.verify();
    }

    @Test
    @DisplayName("일치하는 장소가 없으면 200과 빈 목록을 반환한다")
    void returnsEmptyList() throws Exception {
        // given
        naverServer.expect(requestTo(NAVER_LOCAL_URL + "?query=empty&display=5"))
            .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        // when & then
        mvc.perform(get(PLACE_PATH).param("keyword", "empty"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isEmpty());
        naverServer.verify();
    }

    @Test
    @DisplayName("검색어가 비어 있으면 네이버를 호출하지 않고 400을 반환한다")
    void rejectsBlankKeyword() throws Exception {
        // when & then
        mvc.perform(get(PLACE_PATH).param("keyword", " "))
            .andExpect(status().isBadRequest());
        naverServer.verify();
    }

    @Test
    @DisplayName("네이버 호출이 실패하면 502를 반환한다")
    void returnsBadGatewayOnUpstreamError() throws Exception {
        // given
        naverServer.expect(requestTo(NAVER_LOCAL_URL + "?query=place&display=5"))
            .andRespond(withStatus(HttpStatus.FORBIDDEN));

        // when & then
        mvc.perform(get(PLACE_PATH).param("keyword", "place"))
            .andExpect(status().isBadGateway());
        naverServer.verify();
    }

    @Test
    @DisplayName("네이버 검색 자격 증명이 없으면 외부 요청 없이 503을 반환한다")
    void returnsUnavailableWithoutCredentials() throws Exception {
        // given
        RestClient.Builder clientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(clientBuilder).build();
        MeetingPlaceService service = new MeetingPlaceService(clientBuilder, "", "");
        MockMvc unconfiguredMvc = MockMvcBuilders.standaloneSetup(new MeetingPlaceController(service)).build();

        // when & then
        unconfiguredMvc.perform(get(PLACE_PATH).param("keyword", "place"))
            .andExpect(status().isServiceUnavailable());
        server.verify();
    }
}
