package sevendwarfs.minty.minty.meeting.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;
import sevendwarfs.minty.minty.meeting.dto.MeetingPlaceResponseDTO;

@Service
public class MeetingPlaceService {

    private static final String NAVER_API_HUB_URL = "https://naverapihub.apigw.ntruss.com";
    private static final String LOCAL_SEARCH_PATH = "/search/v1/local?query={keyword}&display={limit}";
    private static final int SEARCH_RESULT_LIMIT = 5;
    private static final double SCALED_COORDINATE_DIVISOR = 10_000_000;
    private static final int MAX_LATITUDE = 90;
    private static final int MAX_LONGITUDE = 180;

    private final RestClient client;
    private final boolean credentialsConfigured;

    @Autowired
    public MeetingPlaceService(
        // 설정(naver.api-hub.*)을 먼저 읽고, 없으면 환경변수를 바로 읽는다 (설정 파일을 고치지 않은 환경도 그대로 동작)
        @Value("${naver.api-hub.client-id:${NAVER_API_HUB_CLIENT_ID:}}") String clientId,
        @Value("${naver.api-hub.client-secret:${NAVER_API_HUB_CLIENT_SECRET:}}") String clientSecret
    ) {
        this(createClientBuilder(), clientId, clientSecret);
    }

    MeetingPlaceService(RestClient.Builder clientBuilder, String clientId, String clientSecret) {
        this.credentialsConfigured = StringUtils.hasText(clientId) && StringUtils.hasText(clientSecret);
        this.client = clientBuilder
            .baseUrl(NAVER_API_HUB_URL)
            .defaultHeader("X-NCP-APIGW-API-KEY-ID", clientId)
            .defaultHeader("X-NCP-APIGW-API-KEY", clientSecret)
            .build();
    }

    public List<MeetingPlaceResponseDTO> search(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "장소 검색어를 입력해 주세요.");
        }
        if (!credentialsConfigured) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "장소 검색을 사용할 수 없습니다.");
        }

        NaverLocalResponse response;
        try {
            response = client.get()
                .uri(LOCAL_SEARCH_PATH, keyword.strip(), SEARCH_RESULT_LIMIT)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(NaverLocalResponse.class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "장소 검색 서비스 응답을 받지 못했습니다.");
        }

        if (response == null || response.items() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "장소 검색 서비스 응답 형식이 올바르지 않습니다.");
        }

        return response.items().stream()
            .filter(Objects::nonNull)
            .map(NaverPlace::toResponse)
            .filter(Objects::nonNull)
            .toList();
    }

    private static RestClient.Builder createClientBuilder() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(4));
        return RestClient.builder().requestFactory(requestFactory);
    }

    private static double parseCoordinate(String value, int maxAbsoluteValue) {
        if (!StringUtils.hasText(value)) {
            return Double.NaN;
        }
        try {
            double coordinate = Double.parseDouble(value);
            // 지역 검색의 정수 좌표는 WGS84 도 단위 값에 10^7을 곱한 값입니다.
            if (Math.abs(coordinate) > maxAbsoluteValue && coordinate == Math.rint(coordinate)) {
                coordinate /= SCALED_COORDINATE_DIVISOR;
            }
            return Math.abs(coordinate) <= maxAbsoluteValue ? coordinate : Double.NaN;
        } catch (NumberFormatException exception) {
            return Double.NaN;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record NaverLocalResponse(List<NaverPlace> items) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record NaverPlace(String title, String address, String roadAddress, String mapx, String mapy) {

        private MeetingPlaceResponseDTO toResponse() {
            double latitude = parseCoordinate(mapy, MAX_LATITUDE);
            double longitude = parseCoordinate(mapx, MAX_LONGITUDE);
            String placeAddress = StringUtils.hasText(roadAddress) ? roadAddress : address;
            if (!StringUtils.hasText(title) || !StringUtils.hasText(placeAddress)
                || Double.isNaN(latitude) || Double.isNaN(longitude)) {
                return null;
            }
            String name = HtmlUtils.htmlUnescape(title.replace("<b>", "").replace("</b>", ""));
            return new MeetingPlaceResponseDTO(name, placeAddress, latitude, longitude);
        }
    }
}
