//package sevendwarfs.minty.minty.overview.controller;
//
//import java.time.LocalDateTime;
//import java.util.List;
//import java.util.stream.Stream;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.params.ParameterizedTest;
//import org.junit.jupiter.params.provider.Arguments;
//import org.junit.jupiter.params.provider.MethodSource;
//import org.junit.jupiter.params.provider.ValueSource;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
//import org.springframework.data.domain.PageImpl;
//import org.springframework.data.domain.PageRequest;
//import org.springframework.http.HttpHeaders;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.bean.override.mockito.MockitoBean;
//import org.springframework.test.util.ReflectionTestUtils;
//import org.springframework.test.web.servlet.MockMvc;
//import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
//import sevendwarfs.minty.minty.common.dto.ResponseMessage;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.meeting.entity.Meeting;
//import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
//import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
//import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
//import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
//import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;
//import sevendwarfs.minty.minty.overview.dto.OverviewSort;
//import sevendwarfs.minty.minty.overview.dto.OverviewSortDirection;
//import sevendwarfs.minty.minty.overview.dto.OverviewSortKey;
//import sevendwarfs.minty.minty.overview.dto.PageResponse;
//import sevendwarfs.minty.minty.overview.service.OverviewService;
//
//import static org.hamcrest.Matchers.nullValue;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.anyBoolean;
//import static org.mockito.ArgumentMatchers.anyLong;
//import static org.mockito.BDDMockito.given;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//
//// 실제 보안 체인과 JWT 필터를 거쳐 로그인 회원 ID가 토큰에서 오는지 함께 확인한다.
//@SpringBootTest
//@AutoConfigureMockMvc
//@ActiveProfiles("test")
//class OverviewControllerTest {
//
//    private static final Long MEMBER_ID = 1L;
//    private static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 15, 14, 0);
//
//    @Autowired
//    private MockMvc mockMvc;
//
//    @Autowired
//    private JwtTokenProvider jwtTokenProvider;
//
//    @MockitoBean
//    private OverviewService overviewService;
//
//    @Test
//    @DisplayName("목록 항목은 내 역할, 회의실 이름, 외부 장소, 회의·회의록 상태를 JSON으로 돌려준다")
//    void findMeetings_response() throws Exception {
//        // given
//        PageResponse<MeetingOverviewResponse> page = PageResponse.from(new PageImpl<>(List.of(
//                MeetingOverviewResponse.from(meeting(10L, "가람실", null, MeetingStatus.IN_PROGRESS), null,
//                        ParticipantRole.HOST),
//                MeetingOverviewResponse.from(meeting(11L, null, "카페 나무", MeetingStatus.ENDED),
//                        MinutesStatus.COMPLETED, null)), PageRequest.of(0, 2), 3));
//        given(overviewService.findMeetings(MEMBER_ID, PageRequest.of(0, 2), OverviewSort.DEFAULT, false, null))
//                .willReturn(page);
//
//        // when & then
//        mockMvc.perform(authorized(get("/api/overview").param("page", "0").param("size", "2")))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.message").value(ResponseMessage.SUCCESS.getMessage()))
//                .andExpect(jsonPath("$.data.content[0].meetingId").value(10))
//                .andExpect(jsonPath("$.data.content[0].myRole").value("HOST"))
//                .andExpect(jsonPath("$.data.content[0].meetingRoomName").value("가람실"))
//                .andExpect(jsonPath("$.data.content[0].location").value(nullValue()))
//                .andExpect(jsonPath("$.data.content[0].meetingStatus").value("IN_PROGRESS"))
//                .andExpect(jsonPath("$.data.content[0].minuteStatus").value(nullValue()))
//                .andExpect(jsonPath("$.data.content[0].startAt").value("2026-12-15T14:00:00"))
//                .andExpect(jsonPath("$.data.content[1].myRole").value(nullValue()))
//                .andExpect(jsonPath("$.data.content[1].meetingRoomName").value(nullValue()))
//                .andExpect(jsonPath("$.data.content[1].location").value("카페 나무"))
//                .andExpect(jsonPath("$.data.content[1].minuteStatus").value("COMPLETED"))
//                .andExpect(jsonPath("$.data.totalElements").value(3))
//                .andExpect(jsonPath("$.data.totalPages").value(2))
//                .andExpect(jsonPath("$.data.hasNext").value(true));
//    }
//
//    @ParameterizedTest(name = "{0} {1}")
//    @MethodSource("sortParameters")
//    @DisplayName("sortBy와 direction을 함께 보내면 그 열과 방향으로, absentOnly는 그대로 세 경로에 넘긴다")
//    void findMeetings_sortAndFilter(String sortBy, String direction, OverviewSortKey key,
//            OverviewSortDirection sortDirection) throws Exception {
//        // given
//        OverviewSort sort = new OverviewSort(key, sortDirection);
//        PageRequest pageable = PageRequest.of(1, 5);
//        given(overviewService.findMeetings(anyLong(), any(), any(), anyBoolean(), any())).willReturn(emptyPage());
//        given(overviewService.findMyMeetings(anyLong(), any(), any(), anyBoolean(), any())).willReturn(emptyPage());
//        given(overviewService.findDepartmentMeetings(anyLong(), any(), any(), anyBoolean(), any()))
//                .willReturn(emptyPage());
//
//        // when
//        for (String path : List.of("/api/overview", "/api/overview/me", "/api/overview/department")) {
//            mockMvc.perform(authorized(get(path).param("page", "1").param("size", "5")
//                            .param("sortBy", sortBy).param("direction", direction).param("absentOnly", "true")))
//                    .andExpect(status().isOk());
//        }
//
//        // then
//        verify(overviewService).findMeetings(MEMBER_ID, pageable, sort, true, null);
//        verify(overviewService).findMyMeetings(MEMBER_ID, pageable, sort, true, null);
//        verify(overviewService).findDepartmentMeetings(MEMBER_ID, pageable, sort, true, null);
//    }
//
//    @Test
//    @DisplayName("keyword는 세 경로 모두 받은 값 그대로 서비스에 넘기고, 공백 정리는 조회 조건에서 한다")
//    void findMeetings_keyword() throws Exception {
//        // given
//        String keyword = "  100% a_b 회고  ";
//        given(overviewService.findMeetings(anyLong(), any(), any(), anyBoolean(), any())).willReturn(emptyPage());
//        given(overviewService.findMyMeetings(anyLong(), any(), any(), anyBoolean(), any())).willReturn(emptyPage());
//        given(overviewService.findDepartmentMeetings(anyLong(), any(), any(), anyBoolean(), any()))
//                .willReturn(emptyPage());
//
//        // when
//        for (String path : List.of("/api/overview", "/api/overview/me", "/api/overview/department")) {
//            mockMvc.perform(authorized(get(path).param("page", "0").param("size", "10")
//                            .param("keyword", keyword)))
//                    .andExpect(status().isOk());
//        }
//
//        // then
//        PageRequest pageable = PageRequest.of(0, 10);
//        verify(overviewService).findMeetings(MEMBER_ID, pageable, OverviewSort.DEFAULT, false, keyword);
//        verify(overviewService).findMyMeetings(MEMBER_ID, pageable, OverviewSort.DEFAULT, false, keyword);
//        verify(overviewService).findDepartmentMeetings(MEMBER_ID, pageable, OverviewSort.DEFAULT, false, keyword);
//    }
//
//    static Stream<Arguments> sortParameters() {
//        return Stream.of(
//                Arguments.of("title", "asc", OverviewSortKey.TITLE, OverviewSortDirection.ASC),
//                Arguments.of("myRole", "desc", OverviewSortKey.MY_ROLE, OverviewSortDirection.DESC),
//                Arguments.of("location", "asc", OverviewSortKey.LOCATION, OverviewSortDirection.ASC),
//                Arguments.of("startAt", "desc", OverviewSortKey.START_AT, OverviewSortDirection.DESC),
//                Arguments.of("meetingStatus", "asc", OverviewSortKey.MEETING_STATUS, OverviewSortDirection.ASC),
//                Arguments.of("action", "desc", OverviewSortKey.ACTION, OverviewSortDirection.DESC));
//    }
//
//    @Test
//    @DisplayName("정렬·필터·검색 쿼리를 생략하면 기본 순서, absentOnly=false, keyword 없음으로 부른다")
//    void findMyMeetings_defaults() throws Exception {
//        // given
//        given(overviewService.findMyMeetings(anyLong(), any(), any(), anyBoolean(), any())).willReturn(emptyPage());
//
//        // when
//        mockMvc.perform(authorized(get("/api/overview/me").param("page", "0").param("size", "10")))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.data.content").isEmpty())
//                .andExpect(jsonPath("$.data.totalPages").value(0));
//
//        // then
//        verify(overviewService).findMyMeetings(MEMBER_ID, PageRequest.of(0, 10), OverviewSort.DEFAULT, false, null);
//    }
//
//    @ParameterizedTest(name = "{0}")
//    @MethodSource("invalidQueries")
//    @DisplayName("허용하지 않는 정렬 값, 짝이 없는 정렬 쿼리, 잘못된 absentOnly·page는 400이다")
//    void findMeetings_invalidQuery(String query, String parameter) throws Exception {
//        // when & then
//        for (String path : List.of("/api/overview", "/api/overview/me", "/api/overview/department")) {
//            mockMvc.perform(authorized(get(path + "?" + query)))
//                    .andExpect(status().isBadRequest())
//                    .andExpect(jsonPath("$.status").value(400))
//                    .andExpect(jsonPath("$.message").value(ResponseMessage.FAILURE.getMessage()))
//                    .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"))
//                    .andExpect(jsonPath("$.data.detail").value(parameter));
//        }
//        verifyNoInteractions(overviewService);
//    }
//
//    static Stream<Arguments> invalidQueries() {
//        return Stream.of(
//                Arguments.of("page=0&size=10&sortBy=createdAt&direction=asc", "sortBy"),
//                Arguments.of("page=0&size=10&sortBy=TITLE&direction=asc", "sortBy"),
//                Arguments.of("page=0&size=10&sortBy=&direction=asc", "sortBy"),
//                Arguments.of("page=0&size=10&sortBy=title&direction=ASC", "direction"),
//                Arguments.of("page=0&size=10&sortBy=title&direction=up", "direction"),
//                Arguments.of("page=0&size=10&sortBy=title", "direction"),
//                Arguments.of("page=0&size=10&direction=desc", "sortBy"),
//                Arguments.of("page=0&size=10&absentOnly=maybe", "absentOnly"),
//                Arguments.of("size=10", "page"),
//                Arguments.of("page=first&size=10", "page"));
//    }
//
//    @ParameterizedTest
//    @ValueSource(strings = {"/api/overview", "/api/overview/me", "/api/overview/department"})
//    @DisplayName("토큰이 없으면 401이고 서비스를 부르지 않는다")
//    void findMeetings_unauthorized(String path) throws Exception {
//        // when & then
//        mockMvc.perform(get(path).param("page", "0").param("size", "10"))
//                .andExpect(status().isUnauthorized());
//        verifyNoInteractions(overviewService);
//    }
//
//    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request) {
//        return request.header(HttpHeaders.AUTHORIZATION,
//                JwtTokenProvider.BEARER_PREFIX + jwtTokenProvider.createAccessToken(MEMBER_ID));
//    }
//
//    private static PageResponse<MeetingOverviewResponse> emptyPage() {
//        return PageResponse.from(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));
//    }
//
//    private static Meeting meeting(Long id, String roomName, String location, MeetingStatus status) {
//        MeetingRoom room = roomName == null ? null : MeetingRoom.builder().name(roomName).capacity(10).build();
//        Meeting meeting = Meeting.builder().meetingRoom(room).location(location).title("주간 회의")
//                .maxParticipants(10).startAt(START_AT).endAt(START_AT.plusHours(1)).build();
//        ReflectionTestUtils.setField(meeting, "id", id);
//        ReflectionTestUtils.setField(meeting, "status", status);
//        return meeting;
//    }
//}
