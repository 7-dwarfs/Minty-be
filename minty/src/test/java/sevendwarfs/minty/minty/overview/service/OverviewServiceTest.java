package sevendwarfs.minty.minty.overview.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Department;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;
import sevendwarfs.minty.minty.overview.dto.OverviewSort;
import sevendwarfs.minty.minty.overview.dto.OverviewSortDirection;
import sevendwarfs.minty.minty.overview.dto.OverviewSortKey;
import sevendwarfs.minty.minty.overview.dto.PageResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static sevendwarfs.minty.minty.meeting.entity.InviteStatus.ACCEPTED;
import static sevendwarfs.minty.minty.meeting.entity.InviteStatus.CANCELED;
import static sevendwarfs.minty.minty.meeting.entity.InviteStatus.DECLINED;
import static sevendwarfs.minty.minty.meeting.entity.InviteStatus.PENDING;
import static sevendwarfs.minty.minty.meeting.entity.ParticipantRole.ATTENDEE;
import static sevendwarfs.minty.minty.meeting.entity.ParticipantRole.HOST;

/**
 * 회의 목록 세 탭의 범위, 내 역할, 장소, 상태, 미참석 필터, 정렬, 페이지를 H2에서 함께 확인합니다.
 * 회의 키(IP1 등)는 진행 중(IP), 예약됨(S), 종료(E)를 뜻하고, 정렬 기대값은 규칙에서 손으로 계산한 순서입니다.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class OverviewServiceTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 15, 10, 0);
    private static final int WHOLE_PAGE_SIZE = 100;
    private static final int SMALL_PAGE_SIZE = 3;

    // 로그인 회원(me) 기준 기본 순서: 내 진행 중(IP1) → 내 예약(S1·S2·S4, 가까운 순) → 다른 사람의 진행 중(IP2)
    // → 다른 사람의 예약(S3) → 종료(역할 무관 최신순, E4·E5는 시작이 같아 회의 ID 오름차순)
    private static final List<String> DEFAULT_ORDER =
            List.of("IP1", "S1", "S2", "S4", "IP2", "S3", "E1", "E2", "E3", "E4", "E5");
    private static final Set<String> MINE = Set.of("IP1", "S2", "S4", "E1", "S1", "E3", "E5");
    private static final Set<String> NOT_IN_DEPARTMENT = Set.of("S3");
    private static final Set<String> ABSENT = Set.of("IP2", "S3", "E2", "E4");

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private OverviewService overviewService;

    private Fixture fixture;

    @BeforeEach
    void setUp() {
        fixture = createFixture();
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("전체 회의는 같은 회사 회원이 참여한 회의를 기본 순서로 보여 주고 취소·다른 회사 회의는 뺀다")
    void findMeetings_defaultOrder() {
        // when
        PageResponse<MeetingOverviewResponse> response =
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null);

        // then
        assertThat(keys(response)).containsExactlyElementsOf(DEFAULT_ORDER);
        assertThat(response.getTotalElements()).isEqualTo(DEFAULT_ORDER.size());
    }

    @Test
    @DisplayName("기본 순서에서 내 예약 회의는 다른 사람의 진행 중 회의보다 앞이고, 종료 회의는 역할과 관계없이 최신순이다")
    void findMeetings_defaultOrderGroups() {
        // when
        PageResponse<MeetingOverviewResponse> response =
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null);
        List<MeetingOverviewResponse> meetings = response.getContent();
        List<String> keys = keys(response);

        // then
        // 내 예약(S4, 시작 +3일)이 다른 사람의 진행 중(IP2)보다 앞이다
        assertThat(keys.indexOf("S4")).isLessThan(keys.indexOf("IP2"));
        assertThat(roles(response).get("S4")).isEqualTo(HOST);
        assertThat(roles(response).get("IP2")).isNull();
        // 종료 회의는 HOST·null·ATTENDEE가 섞여도 시작 최신순이다
        List<MeetingOverviewResponse> ended = meetings.stream()
                .filter(meeting -> meeting.getMeetingStatus() == MeetingStatus.ENDED).toList();
        assertThat(ended).extracting(MeetingOverviewResponse::getMyRole)
                .containsExactly(HOST, null, ATTENDEE, null, ATTENDEE);
        assertThat(ended).extracting(MeetingOverviewResponse::getStartAt)
                .isSortedAccordingTo(Comparator.reverseOrder());
        assertThat(keys.subList(keys.size() - ended.size(), keys.size()))
                .containsExactly("E1", "E2", "E3", "E4", "E5");
    }

    @Test
    @DisplayName("기본 순서는 페이지를 나누기 전에 적용되어 쪽마다 이어지고 합계는 그대로다")
    void findMeetings_defaultOrderPages() {
        // when
        List<List<String>> pages = new ArrayList<>();
        for (int page = 0; page < 4; page++) {
            PageResponse<MeetingOverviewResponse> response = overviewService.findMeetings(fixture.me(),
                    PageRequest.of(page, SMALL_PAGE_SIZE), OverviewSort.DEFAULT, false, null);
            assertThat(response.getTotalElements()).isEqualTo(DEFAULT_ORDER.size());
            pages.add(keys(response));
        }

        // then
        assertThat(pages).containsExactly(
                List.of("IP1", "S1", "S2"),
                List.of("S4", "IP2", "S3"),
                List.of("E1", "E2", "E3"),
                List.of("E4", "E5"));
    }

    @Test
    @DisplayName("내 역할은 개설한 호스트면 초대 상태와 관계없이 HOST, 수락한 참여자면 ATTENDEE, 나머지는 null이다")
    void findMeetings_myRole() {
        // when
        Map<String, ParticipantRole> myRoles = roles(
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null));
        Map<String, ParticipantRole> mateRoles = roles(
                overviewService.findMeetings(fixture.mate(), whole(), OverviewSort.DEFAULT, false, null));

        // then
        Map<String, ParticipantRole> expectedMine = new HashMap<>();
        expectedMine.put("IP1", HOST);
        expectedMine.put("IP2", null);
        expectedMine.put("S1", ATTENDEE);
        expectedMine.put("S2", HOST);
        expectedMine.put("S3", null);
        expectedMine.put("S4", HOST);
        expectedMine.put("E1", HOST);
        expectedMine.put("E2", null);
        expectedMine.put("E3", ATTENDEE);
        expectedMine.put("E4", null);
        expectedMine.put("E5", ATTENDEE);
        assertThat(myRoles).isEqualTo(expectedMine);

        Map<String, ParticipantRole> expectedMate = new HashMap<>();
        expectedMate.put("IP1", null);
        expectedMate.put("IP2", HOST);
        expectedMate.put("S1", HOST);
        expectedMate.put("S2", null);
        expectedMate.put("S3", null);
        expectedMate.put("S4", ATTENDEE);
        expectedMate.put("E1", null);
        expectedMate.put("E2", HOST);
        expectedMate.put("E3", HOST);
        expectedMate.put("E4", HOST);
        expectedMate.put("E5", null);
        assertThat(mateRoles).isEqualTo(expectedMate);
    }

    @Test
    @DisplayName("내 회의는 호스트(초대 수락 여부·참여자 행과 무관)이거나 수락한 회의만 보여 준다")
    void findMyMeetings_hostOrAccepted() {
        // when
        PageResponse<MeetingOverviewResponse> response =
                overviewService.findMyMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null);

        // then
        assertThat(keys(response)).containsExactlyElementsOf(filter(DEFAULT_ORDER, MINE::contains));
        assertThat(response.getContent()).allSatisfy(meeting -> assertThat(meeting.getMyRole()).isNotNull());
        assertThat(response.getTotalElements()).isEqualTo(MINE.size());
    }

    @Test
    @DisplayName("부서 회의는 같은 부서 회원이 참여한 회의이고 거절·대기 회의도 범위 안이면 보인다")
    void findDepartmentMeetings_scope() {
        // when
        PageResponse<MeetingOverviewResponse> response =
                overviewService.findDepartmentMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null);

        // then
        assertThat(keys(response)).containsExactlyElementsOf(
                filter(DEFAULT_ORDER, key -> !NOT_IN_DEPARTMENT.contains(key)));
        assertThat(roles(response)).containsEntry("E2", null).containsEntry("IP2", null);
    }

    @Test
    @DisplayName("다른 회사 회원은 자기 회사 회의만 보고 세 탭이 같다")
    void findMeetings_otherOrganization() {
        // when
        List<String> all = keys(
                overviewService.findMeetings(fixture.outsider(), whole(), OverviewSort.DEFAULT, false, null));
        List<String> mine = keys(
                overviewService.findMyMeetings(fixture.outsider(), whole(), OverviewSort.DEFAULT, false, null));
        List<String> department = keys(
                overviewService.findDepartmentMeetings(fixture.outsider(), whole(), OverviewSort.DEFAULT, false, null));

        // then
        assertThat(all).containsExactly("X1");
        assertThat(mine).containsExactly("X1");
        assertThat(department).containsExactly("X1");
    }

    @Test
    @DisplayName("회사·부서가 없거나 없는 회원이면 빈 페이지를 돌려준다")
    void findMeetings_withoutScope() {
        // when
        PageResponse<MeetingOverviewResponse> noOrganization =
                overviewService.findMeetings(fixture.noOrganization(), whole(), OverviewSort.DEFAULT, false, null);
        PageResponse<MeetingOverviewResponse> noDepartment =
                overviewService.findDepartmentMeetings(fixture.noDepartment(), whole(), OverviewSort.DEFAULT, false,
                        null);
        PageResponse<MeetingOverviewResponse> unknown =
                overviewService.findMeetings(Long.MAX_VALUE, whole(), OverviewSort.DEFAULT, false, null);

        // then
        for (PageResponse<MeetingOverviewResponse> response : List.of(noOrganization, noDepartment, unknown)) {
            assertThat(response.getContent()).isEmpty();
            assertThat(response.getTotalElements()).isZero();
            assertThat(response.getTotalPages()).isZero();
            assertThat(response.isHasNext()).isFalse();
        }
    }

    @Test
    @DisplayName("사내 회의실 회의는 meetingRoomName, 외부 장소 회의는 location 하나만 채운다")
    void findMeetings_place() {
        // when
        Map<String, MeetingOverviewResponse> meetings = byKey(
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null));

        // then
        assertThat(meetings.get("IP1").getMeetingRoomName()).isEqualTo("가람실");
        assertThat(meetings.get("IP1").getLocation()).isNull();
        assertThat(meetings.get("IP2").getMeetingRoomName()).isNull();
        assertThat(meetings.get("IP2").getLocation()).isEqualTo("카페 나무");
        assertThat(meetings.values()).allSatisfy(meeting ->
                assertThat(meeting.getMeetingRoomName() == null).isNotEqualTo(meeting.getLocation() == null));
    }

    @Test
    @DisplayName("회의 상태와 종료 회의의 회의록 상태 네 가지와 null을 그대로 돌려준다")
    void findMeetings_status() {
        // when
        Map<String, MeetingOverviewResponse> meetings = byKey(
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null));

        // then
        assertThat(meetings.get("IP1").getMeetingStatus()).isEqualTo(MeetingStatus.IN_PROGRESS);
        assertThat(meetings.get("S1").getMeetingStatus()).isEqualTo(MeetingStatus.SCHEDULED);
        assertThat(meetings.get("E1").getMeetingStatus()).isEqualTo(MeetingStatus.ENDED);
        assertThat(meetings.get("IP1").getMinuteStatus()).isNull();
        assertThat(meetings.get("S1").getMinuteStatus()).isNull();
        assertThat(meetings.get("E1").getMinuteStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(meetings.get("E2").getMinuteStatus()).isEqualTo(MinutesStatus.PROCESSING);
        assertThat(meetings.get("E3").getMinuteStatus()).isEqualTo(MinutesStatus.FAILED);
        assertThat(meetings.get("E4").getMinuteStatus()).isEqualTo(MinutesStatus.PENDING);
        assertThat(meetings.get("E5").getMinuteStatus()).isNull();
    }

    @Test
    @DisplayName("배포 전이거나 회의록이 없으면 minutesPublished는 false이고, 배포한 회의록만 true다")
    void findMeetings_minutesPublished() {
        // given
        Map<String, MeetingOverviewResponse> before = byKey(
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null));
        Long e1Id = fixture.keys().entrySet().stream().filter(entry -> entry.getValue().equals("E1"))
                .findFirst().orElseThrow().getKey();
        Minutes e1Minutes = entityManager.createQuery("select mi from Minutes mi where mi.meeting.id = :id",
                Minutes.class).setParameter("id", e1Id).getSingleResult();
        ReflectionTestUtils.setField(e1Minutes, "publishedAt", BASE);
        entityManager.flush();
        entityManager.clear();

        // when
        List<PageResponse<MeetingOverviewResponse>> lists = List.of(
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null),
                overviewService.findMyMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null),
                overviewService.findDepartmentMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null));

        // then
        assertThat(before.get("E1").getMinuteStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(before.values()).allSatisfy(meeting -> assertThat(meeting.isMinutesPublished()).isFalse());
        for (PageResponse<MeetingOverviewResponse> list : lists) {
            Map<String, MeetingOverviewResponse> meetings = byKey(list);
            assertThat(meetings.get("E1").isMinutesPublished()).isTrue();
            assertThat(meetings.get("E1").getMinuteStatus()).isEqualTo(MinutesStatus.COMPLETED);
            meetings.forEach((key, meeting) -> {
                if (!key.equals("E1")) {
                    assertThat(meeting.isMinutesPublished()).as(key).isFalse();
                }
            });
        }
        // 회의록이 실패 상태이거나 없는 회의도 false다
        assertThat(byKey(lists.get(0)).get("E3").isMinutesPublished()).isFalse();
        assertThat(byKey(lists.get(0)).get("E5").isMinutesPublished()).isFalse();
    }

    @Test
    @DisplayName("미참석 회의만 보면 전체·부서는 내 역할이 없는 회의만, 내 회의는 0건이고 합계도 그 기준이다")
    void findMeetings_absentOnly() {
        // when
        PageResponse<MeetingOverviewResponse> all =
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, true, null);
        PageResponse<MeetingOverviewResponse> department =
                overviewService.findDepartmentMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, true, null);
        PageResponse<MeetingOverviewResponse> mine =
                overviewService.findMyMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, true, null);

        // then
        assertThat(keys(all)).containsExactlyElementsOf(filter(DEFAULT_ORDER, ABSENT::contains));
        assertThat(all.getTotalElements()).isEqualTo(ABSENT.size());
        assertThat(all.getContent()).allSatisfy(meeting -> assertThat(meeting.getMyRole()).isNull());
        assertThat(keys(department)).containsExactlyElementsOf(
                filter(DEFAULT_ORDER, key -> ABSENT.contains(key) && !NOT_IN_DEPARTMENT.contains(key)));
        assertThat(mine.getContent()).isEmpty();
        assertThat(mine.getTotalElements()).isZero();
        assertThat(mine.getTotalPages()).isZero();
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("sortedOrders")
    @DisplayName("열 정렬은 진행 중 회의를 맨 위에 두고 묶음마다 그 열로, 동률은 기본 순서로 정하며 세 탭은 범위만 다르다")
    void findMeetings_sorted(OverviewSortKey key, OverviewSortDirection direction, List<String> expected) {
        // given
        OverviewSort sort = new OverviewSort(key, direction);

        // when
        List<String> all = keys(overviewService.findMeetings(fixture.me(), whole(), sort, false, null));
        List<String> mine = keys(overviewService.findMyMeetings(fixture.me(), whole(), sort, false, null));
        List<String> department =
                keys(overviewService.findDepartmentMeetings(fixture.me(), whole(), sort, false, null));
        List<String> absent = keys(overviewService.findMeetings(fixture.me(), whole(), sort, true, null));

        // then
        assertThat(all).containsExactlyElementsOf(expected);
        assertThat(mine).containsExactlyElementsOf(filter(expected, MINE::contains));
        assertThat(department).containsExactlyElementsOf(filter(expected, key2 -> !NOT_IN_DEPARTMENT.contains(key2)));
        assertThat(absent).containsExactlyElementsOf(filter(expected, ABSENT::contains));
    }

    // 진행 중 회의(IP1·IP2)는 열 정렬에서도 맨 위이고, 그 묶음과 나머지 묶음 안에서 각각 고른 열로 정렬한다.
    static Stream<Arguments> sortedOrders() {
        return Stream.of(
                sorted(OverviewSortKey.TITLE, OverviewSortDirection.ASC,
                        "IP2", "IP1", "E2", "S2", "S1", "S3", "E1", "S4", "E4", "E3", "E5"),
                sorted(OverviewSortKey.TITLE, OverviewSortDirection.DESC,
                        "IP1", "IP2", "E5", "E3", "S4", "E4", "E1", "S3", "S1", "S2", "E2"),
                sorted(OverviewSortKey.MY_ROLE, OverviewSortDirection.ASC,
                        "IP1", "IP2", "S2", "S4", "E1", "S1", "E3", "E5", "S3", "E2", "E4"),
                sorted(OverviewSortKey.MY_ROLE, OverviewSortDirection.DESC,
                        "IP1", "IP2", "S1", "E3", "E5", "S2", "S4", "E1", "S3", "E2", "E4"),
                sorted(OverviewSortKey.LOCATION, OverviewSortDirection.ASC,
                        "IP1", "IP2", "S4", "E5", "E2", "S1", "E1", "E4", "S3", "E3", "S2"),
                sorted(OverviewSortKey.LOCATION, OverviewSortDirection.DESC,
                        "IP2", "IP1", "S2", "S3", "E3", "S1", "E1", "E4", "E2", "E5", "S4"),
                sorted(OverviewSortKey.START_AT, OverviewSortDirection.ASC,
                        "IP2", "IP1", "E4", "E5", "E3", "E2", "E1", "S1", "S3", "S2", "S4"),
                sorted(OverviewSortKey.START_AT, OverviewSortDirection.DESC,
                        "IP1", "IP2", "S4", "S2", "S1", "S3", "E1", "E2", "E3", "E4", "E5"),
                sorted(OverviewSortKey.MEETING_STATUS, OverviewSortDirection.ASC,
                        "IP1", "IP2", "S1", "S2", "S4", "S3", "E4", "E5", "E2", "E1", "E3"),
                sorted(OverviewSortKey.MEETING_STATUS, OverviewSortDirection.DESC,
                        "IP1", "IP2", "E3", "E1", "E2", "E4", "E5", "S1", "S2", "S4", "S3"),
                sorted(OverviewSortKey.ACTION, OverviewSortDirection.ASC,
                        "IP1", "IP2", "S1", "S2", "S4", "S3", "E1", "E2", "E3", "E4", "E5"),
                sorted(OverviewSortKey.ACTION, OverviewSortDirection.DESC,
                        "IP1", "IP2", "S1", "S2", "S4", "S3", "E1", "E2", "E3", "E4", "E5"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("noInProgressOrders")
    @DisplayName("진행 중 회의가 없는 탭도 같은 규칙으로 정렬한다")
    void findMyMeetings_sortedWithoutInProgress(OverviewSortKey key, OverviewSortDirection direction,
            List<String> expected) {
        // given
        OverviewSort sort = key == null ? OverviewSort.DEFAULT : new OverviewSort(key, direction);

        // when
        PageResponse<MeetingOverviewResponse> response =
                overviewService.findMyMeetings(fixture.designer(), whole(), sort, false, null);

        // then
        assertThat(keys(response)).containsExactlyElementsOf(expected);
        assertThat(response.getContent()).noneSatisfy(meeting ->
                assertThat(meeting.getMeetingStatus()).isEqualTo(MeetingStatus.IN_PROGRESS));
    }

    // designer의 내 회의는 S3(예약됨, 다솜실, 시작 +1일)과 E5(종료·요약 없음, 강남 스터디룸, 시작 -4일)이고 둘 다 HOST다.
    static Stream<Arguments> noInProgressOrders() {
        return Stream.of(
                sorted(null, null, "S3", "E5"),
                sorted(OverviewSortKey.TITLE, OverviewSortDirection.DESC, "E5", "S3"),
                sorted(OverviewSortKey.MY_ROLE, OverviewSortDirection.DESC, "S3", "E5"),
                sorted(OverviewSortKey.LOCATION, OverviewSortDirection.ASC, "E5", "S3"),
                sorted(OverviewSortKey.START_AT, OverviewSortDirection.ASC, "E5", "S3"),
                sorted(OverviewSortKey.MEETING_STATUS, OverviewSortDirection.DESC, "E5", "S3"),
                sorted(OverviewSortKey.ACTION, OverviewSortDirection.DESC, "S3", "E5"));
    }

    @Test
    @DisplayName("열 정렬 뒤에 정렬 값 없이 다시 부르면 기본 순서로 돌아온다")
    void findMeetings_backToDefault() {
        // given
        overviewService.findMeetings(fixture.me(), whole(),
                new OverviewSort(OverviewSortKey.TITLE, OverviewSortDirection.ASC), false, null);

        // when
        PageResponse<MeetingOverviewResponse> response =
                overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false, null);

        // then
        assertThat(keys(response)).containsExactlyElementsOf(DEFAULT_ORDER);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("sortedOrders")
    @DisplayName("작은 페이지로 넘겨 이어 붙이면 한 번에 읽은 순서와 같고 겹치거나 빠진 회의가 없다")
    void findMeetings_pageBoundary(OverviewSortKey key, OverviewSortDirection direction, List<String> expected) {
        // given
        OverviewSort sort = new OverviewSort(key, direction);

        // when & then
        assertPagesJoinToWhole(pageable -> overviewService.findMeetings(fixture.me(), pageable, sort, false, null));
        assertPagesJoinToWhole(pageable -> overviewService.findMyMeetings(fixture.me(), pageable, sort, false, null));
        assertPagesJoinToWhole(
                pageable -> overviewService.findDepartmentMeetings(fixture.me(), pageable, sort, false, null));
        assertPagesJoinToWhole(pageable -> overviewService.findMeetings(fixture.me(), pageable, sort, true, null));
    }

    @Test
    @DisplayName("기본 순서도 페이지 경계에서 이어지고 범위 밖 페이지는 빈 내용과 같은 합계를 준다")
    void findMeetings_defaultPageBoundary() {
        // when & then
        assertPagesJoinToWhole(
                pageable -> overviewService.findMeetings(fixture.me(), pageable, OverviewSort.DEFAULT, false, null));
        assertPagesJoinToWhole(
                pageable -> overviewService.findMyMeetings(fixture.me(), pageable, OverviewSort.DEFAULT, false, null));
        assertPagesJoinToWhole(pageable ->
                overviewService.findDepartmentMeetings(fixture.me(), pageable, OverviewSort.DEFAULT, true, null));
    }

    @Test
    @DisplayName("한 페이지 조회의 SQL 수는 페이지 크기와 관계없이 같다 (회의마다 추가 조회 없음)")
    void findMeetings_constantQueryCount() {
        // given
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        OverviewSort sort = new OverviewSort(OverviewSortKey.MEETING_STATUS, OverviewSortDirection.DESC);

        // when
        long allSmall = countStatements(statistics,
                () -> overviewService.findMeetings(fixture.me(), PageRequest.of(0, 2), sort, false, null));
        long allLarge = countStatements(statistics,
                () -> overviewService.findMeetings(fixture.me(), PageRequest.of(0, 8), sort, false, null));
        long mineSmall = countStatements(statistics,
                () -> overviewService.findMyMeetings(fixture.me(), PageRequest.of(0, 2), sort, false, null));
        long mineLarge = countStatements(statistics,
                () -> overviewService.findMyMeetings(fixture.me(), PageRequest.of(0, 6), sort, false, null));

        // then
        // 전체: 회원 1번 + 목록 1번 + 합계 1번, 내 회의: 목록 1번 + 합계 1번
        assertThat(allSmall).isEqualTo(3L);
        assertThat(allLarge).isEqualTo(allSmall);
        assertThat(mineSmall).isEqualTo(2L);
        assertThat(mineLarge).isEqualTo(mineSmall);
    }

    @Test
    @DisplayName("검색어는 회의명, 개설한 회원 이름, 수락한 참여자 이름에 부분 일치하고 대소문자를 가리지 않으며 기본 순서는 그대로다")
    void findMeetings_keyword() {
        // when
        PageResponse<MeetingOverviewResponse> title = search(fixture.me(), "회고");
        PageResponse<MeetingOverviewResponse> myName = search(fixture.me(), "overview-me");
        PageResponse<MeetingOverviewResponse> upperCase = search(fixture.me(), "OVERVIEW-ME");
        PageResponse<MeetingOverviewResponse> designerName = search(fixture.me(), "overview-designer");

        // then
        assertThat(keys(title)).containsExactly("E1", "E3");
        assertThat(title.getTotalElements()).isEqualTo(2);
        // 개설한 IP1·S2·S4·E1과 수락한 S1·E3·E5만 맞고, 초대 대기(IP2)·거절(E2)·초대 취소(E4)는 이름으로 찾지 않는다
        assertThat(keys(myName)).containsExactlyElementsOf(filter(DEFAULT_ORDER, MINE::contains));
        assertThat(myName.getTotalElements()).isEqualTo(MINE.size());
        assertThat(keys(upperCase)).isEqualTo(keys(myName));
        assertThat(keys(designerName)).containsExactly("S3", "E5");
    }

    @Test
    @DisplayName("한 회의가 회의명과 여러 사람 이름에 함께 맞아도 한 번만 나오고 합계도 회의 수다")
    void findMeetings_keywordWithoutDuplicates() {
        // when
        // overview-m은 overview-me와 overview-mate에 모두 맞아 S1·S4처럼 두 사람이 함께 있는 회의가 있다
        PageResponse<MeetingOverviewResponse> response = search(fixture.me(), "overview-m");

        // then
        assertThat(keys(response)).doesNotHaveDuplicates()
                .containsExactlyElementsOf(filter(DEFAULT_ORDER, key -> !key.equals("S3")));
        assertThat(response.getTotalElements()).isEqualTo(DEFAULT_ORDER.size() - 1);
    }

    @Test
    @DisplayName("검색어의 앞뒤 공백은 지우고, 없거나 공백뿐이면 검색하지 않은 결과와 같다")
    void findMeetings_keywordBlank() {
        // when
        PageResponse<MeetingOverviewResponse> trimmed = search(fixture.me(), "  회고\t　");
        List<PageResponse<MeetingOverviewResponse>> blanks =
                Stream.of(null, "", "   ", "　").map(keyword -> search(fixture.me(), keyword)).toList();

        // then
        assertThat(keys(trimmed)).containsExactly("E1", "E3");
        assertThat(blanks).allSatisfy(response -> {
            assertThat(keys(response)).containsExactlyElementsOf(DEFAULT_ORDER);
            assertThat(response.getTotalElements()).isEqualTo(DEFAULT_ORDER.size());
        });
    }

    @Test
    @DisplayName("검색어 속 %, _, !, \\는 글자 그대로 찾고 SQL 조각을 넣어도 조건이 바뀌지 않는다")
    void findMeetings_keywordLikeCharacters() {
        // given
        Member me = entityManager.find(Member.class, fixture.me());
        for (String[] meeting : new String[][] {{"K1", "할인 100% 회의"}, {"K2", "a_b 점검"}, {"K3", "느낌표! 공지"},
                {"K4", "경로\\설명"}}) {
            invite(meeting(fixture.keys(), meeting[0], me, null, "외부 장소", meeting[1], MeetingStatus.SCHEDULED,
                    BASE.plusDays(10)), me, HOST, ACCEPTED);
        }
        entityManager.flush();
        entityManager.clear();

        // when, then
        assertThat(keys(search(fixture.me(), "%"))).containsExactly("K1");
        assertThat(keys(search(fixture.me(), "0%"))).containsExactly("K1");
        assertThat(keys(search(fixture.me(), "_"))).containsExactly("K2");
        assertThat(keys(search(fixture.me(), "!"))).containsExactly("K3");
        assertThat(keys(search(fixture.me(), "\\"))).containsExactly("K4");
        assertThat(search(fixture.me(), "' or '1'='1").getTotalElements()).isZero();
    }

    @Test
    @DisplayName("검색은 탭 범위 안에서만 하고, 다른 회사 회원의 이름으로는 회의를 찾지 않는다")
    void findMeetings_keywordOtherOrganization() {
        // given
        // 우리 회사 회의에 다른 회사 회원이 수락한 참여자로 있다
        Member me = entityManager.find(Member.class, fixture.me());
        Member outsider = entityManager.find(Member.class, fixture.outsider());
        Meeting together = meeting(fixture.keys(), "T1", me, null, "협력사 본사", "협력사 정기 회의",
                MeetingStatus.SCHEDULED, BASE.plusDays(10));
        invite(together, me, HOST, ACCEPTED);
        invite(together, outsider, ATTENDEE, ACCEPTED);
        entityManager.flush();
        entityManager.clear();

        // when, then
        // 다른 회사 회의(X1)는 회의명이나 그 회사 회원 이름으로도 나오지 않는다
        assertThat(search(fixture.me(), "다른 회사").getTotalElements()).isZero();
        assertThat(search(fixture.me(), "overview-outsider").getTotalElements()).isZero();
        assertThat(keys(search(fixture.me(), "협력사"))).containsExactly("T1");
        // 다른 회사 회원도 우리 회사 회원 이름으로는 찾지 못하고, 자기 범위의 회의명으로만 찾는다
        assertThat(search(fixture.outsider(), "overview-me").getTotalElements()).isZero();
        assertThat(search(fixture.outsider(), "회고").getTotalElements()).isZero();
        assertThat(keys(search(fixture.outsider(), "협력사"))).containsExactly("T1");
        // 자기 회사 회원(자기 자신) 이름으로는 찾는다. T1은 내 예약이라 종료된 X1보다 앞이다
        assertThat(keys(search(fixture.outsider(), "overview-outsider"))).containsExactly("T1", "X1");
    }

    @Test
    @DisplayName("검색은 세 탭·미참석 필터와 함께 걸리고, 기본 순서와 모든 열 정렬에서 검색 전 순서를 그대로 줄인 결과다")
    void findMeetings_keywordWithTabsAndSorts() {
        // given
        // overview-mate가 개설한 IP2·S1·E2·E3·E4와 수락한 S4
        Set<String> mateMeetings = Set.of("IP2", "S1", "S4", "E2", "E3", "E4");
        List<OverviewSort> sorts = new ArrayList<>(List.of(OverviewSort.DEFAULT));
        for (OverviewSortKey key : OverviewSortKey.values()) {
            for (OverviewSortDirection direction : OverviewSortDirection.values()) {
                sorts.add(new OverviewSort(key, direction));
            }
        }

        for (OverviewSort sort : sorts) {
            // when
            List<String> all = keys(overviewService.findMeetings(fixture.me(), whole(), sort, false, "overview-mate"));
            List<String> mine =
                    keys(overviewService.findMyMeetings(fixture.me(), whole(), sort, false, "overview-mate"));
            List<String> department =
                    keys(overviewService.findDepartmentMeetings(fixture.me(), whole(), sort, false, "overview-mate"));
            List<String> absent =
                    keys(overviewService.findMeetings(fixture.me(), whole(), sort, true, "overview-mate"));

            // then
            assertThat(all).as("%s all", sort)
                    .containsExactlyElementsOf(filter(unsearched(sort, false), mateMeetings::contains));
            assertThat(mine).as("%s mine", sort).containsExactlyElementsOf(filter(
                    keys(overviewService.findMyMeetings(fixture.me(), whole(), sort, false, null)),
                    mateMeetings::contains));
            assertThat(department).as("%s department", sort).containsExactlyElementsOf(filter(
                    keys(overviewService.findDepartmentMeetings(fixture.me(), whole(), sort, false, null)),
                    mateMeetings::contains));
            assertThat(absent).as("%s absent", sort)
                    .containsExactlyElementsOf(filter(unsearched(sort, true), mateMeetings::contains));
        }
        assertThat(keys(overviewService.findMyMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, false,
                "overview-mate"))).containsExactly("S1", "S4", "E3");
        assertThat(keys(overviewService.findMeetings(fixture.me(), whole(), OverviewSort.DEFAULT, true,
                "overview-mate"))).containsExactly("IP2", "E2", "E4");
    }

    @Test
    @DisplayName("검색 결과도 페이지 경계에서 이어지고 합계·페이지 수는 검색 결과 기준이며 SQL 수는 늘지 않는다")
    void findMeetings_keywordPagesAndQueryCount() {
        // given
        OverviewSort sort = new OverviewSort(OverviewSortKey.TITLE, OverviewSortDirection.ASC);
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // when, then
        assertPagesJoinToWhole(pageable -> overviewService.findMeetings(fixture.me(), pageable,
                OverviewSort.DEFAULT, false, "overview-m"));
        assertPagesJoinToWhole(pageable -> overviewService.findMeetings(fixture.me(), pageable, sort, false,
                "overview-m"));
        assertPagesJoinToWhole(pageable -> overviewService.findMyMeetings(fixture.me(), pageable,
                OverviewSort.DEFAULT, false, "overview-m"));
        assertPagesJoinToWhole(pageable -> overviewService.findDepartmentMeetings(fixture.me(), pageable, sort,
                true, "overview-m"));
        assertThat(overviewService.findMeetings(fixture.me(), PageRequest.of(0, SMALL_PAGE_SIZE),
                OverviewSort.DEFAULT, false, "overview-m").getTotalPages()).isEqualTo(4);
        // 전체: 회원 1번 + 목록 1번 + 합계 1번, 내 회의: 목록 1번 + 합계 1번
        assertThat(countStatements(statistics, () -> overviewService.findMeetings(fixture.me(),
                PageRequest.of(0, 8), sort, false, "overview-m"))).isEqualTo(3L);
        assertThat(countStatements(statistics, () -> overviewService.findMyMeetings(fixture.me(),
                PageRequest.of(0, 6), sort, false, "overview-m"))).isEqualTo(2L);
    }

    private PageResponse<MeetingOverviewResponse> search(Long memberId, String keyword) {
        return overviewService.findMeetings(memberId, whole(), OverviewSort.DEFAULT, false, keyword);
    }

    private List<String> unsearched(OverviewSort sort, boolean absentOnly) {
        return keys(overviewService.findMeetings(fixture.me(), whole(), sort, absentOnly, null));
    }

    private void assertPagesJoinToWhole(Function<Pageable, PageResponse<MeetingOverviewResponse>> query) {
        List<Long> whole = ids(query.apply(whole()));
        int totalPages = (whole.size() + SMALL_PAGE_SIZE - 1) / SMALL_PAGE_SIZE;
        List<Long> joined = new ArrayList<>();
        for (int page = 0; page < totalPages; page++) {
            PageResponse<MeetingOverviewResponse> response = query.apply(PageRequest.of(page, SMALL_PAGE_SIZE));
            assertThat(response.getPage()).isEqualTo(page);
            assertThat(response.getSize()).isEqualTo(SMALL_PAGE_SIZE);
            assertThat(response.getTotalElements()).isEqualTo(whole.size());
            assertThat(response.getTotalPages()).isEqualTo(totalPages);
            assertThat(response.isHasNext()).isEqualTo(page < totalPages - 1);
            joined.addAll(ids(response));
        }
        assertThat(joined).doesNotHaveDuplicates().containsExactlyElementsOf(whole);

        PageResponse<MeetingOverviewResponse> beyond = query.apply(PageRequest.of(totalPages, SMALL_PAGE_SIZE));
        assertThat(beyond.getContent()).isEmpty();
        assertThat(beyond.getTotalElements()).isEqualTo(whole.size());
        assertThat(beyond.isHasNext()).isFalse();
    }

    private long countStatements(Statistics statistics, Runnable query) {
        entityManager.clear();
        statistics.clear();
        query.run();
        return statistics.getPrepareStatementCount();
    }

    private static Arguments sorted(OverviewSortKey key, OverviewSortDirection direction, String... expected) {
        return Arguments.of(key, direction, List.of(expected));
    }

    private static Pageable whole() {
        return PageRequest.of(0, WHOLE_PAGE_SIZE);
    }

    private static List<String> filter(List<String> keys, Predicate<String> condition) {
        return keys.stream().filter(condition).toList();
    }

    private List<Long> ids(PageResponse<MeetingOverviewResponse> response) {
        return response.getContent().stream().map(MeetingOverviewResponse::getMeetingId).toList();
    }

    private List<String> keys(PageResponse<MeetingOverviewResponse> response) {
        return response.getContent().stream().map(meeting -> fixture.keyOf(meeting.getMeetingId())).toList();
    }

    private Map<String, MeetingOverviewResponse> byKey(PageResponse<MeetingOverviewResponse> response) {
        Map<String, MeetingOverviewResponse> meetings = new HashMap<>();
        response.getContent().forEach(meeting -> meetings.put(fixture.keyOf(meeting.getMeetingId()), meeting));
        return meetings;
    }

    private Map<String, ParticipantRole> roles(PageResponse<MeetingOverviewResponse> response) {
        Map<String, ParticipantRole> roles = new HashMap<>();
        response.getContent().forEach(meeting -> roles.put(fixture.keyOf(meeting.getMeetingId()), meeting.getMyRole()));
        return roles;
    }

    private Fixture createFixture() {
        Organization minty = persist(Organization.builder().name("민티 목록").build());
        Organization other = persist(Organization.builder().name("다른 회사 목록").build());
        Department dev = persist(Department.builder().organization(minty).name("개발팀").sortOrder(1).build());
        Department design = persist(Department.builder().organization(minty).name("디자인팀").sortOrder(2).build());
        Department sales = persist(Department.builder().organization(other).name("영업팀").sortOrder(1).build());
        Member me = persist(member("overview-me", minty, dev));
        Member mate = persist(member("overview-mate", minty, dev));
        Member designer = persist(member("overview-designer", minty, design));
        Member outsider = persist(member("overview-outsider", other, sales));
        Member noOrganization = persist(member("overview-no-organization", null, null));
        Member noDepartment = persist(member("overview-no-department", minty, null));
        MeetingRoom garam = persist(room(minty, "가람실"));
        MeetingRoom narae = persist(room(minty, "나래실"));
        MeetingRoom dasom = persist(room(minty, "다솜실"));
        MeetingRoom otherRoom = persist(room(other, "영업 회의실"));

        Map<Long, String> keys = new HashMap<>();
        Meeting ip1 = meeting(keys, "IP1", me, garam, null, "하계 기획 회의", MeetingStatus.IN_PROGRESS,
                BASE.minusHours(1));
        invite(ip1, me, HOST, ACCEPTED);
        Meeting ip2 = meeting(keys, "IP2", mate, null, "카페 나무", "가을 행사 회의", MeetingStatus.IN_PROGRESS,
                BASE.minusHours(2));
        invite(ip2, mate, HOST, ACCEPTED);
        invite(ip2, me, ATTENDEE, PENDING);

        Meeting s1 = meeting(keys, "S1", mate, narae, null, "다음 분기 계획", MeetingStatus.SCHEDULED,
                BASE.plusDays(1));
        invite(s1, mate, HOST, ACCEPTED);
        invite(s1, me, ATTENDEE, ACCEPTED);
        // 초대를 수락하지 않은 호스트 행: 개설한 회원이면 HOST다
        Meeting s2 = meeting(keys, "S2", me, null, "외부 라운지", "나눔 워크숍", MeetingStatus.SCHEDULED,
                BASE.plusDays(2));
        invite(s2, me, HOST, PENDING);
        // S1과 시작 일시가 같아 회의 ID 오름차순으로 S1 다음이다
        Meeting s3 = meeting(keys, "S3", designer, dasom, null, "디자인 리뷰", MeetingStatus.SCHEDULED,
                BASE.plusDays(1));
        invite(s3, designer, HOST, ACCEPTED);
        // 호스트 참여자 행이 없는 회의: 개설한 회원이면 HOST다
        Meeting s4 = meeting(keys, "S4", me, garam, null, "보안 점검", MeetingStatus.SCHEDULED, BASE.plusDays(3));
        invite(s4, mate, ATTENDEE, ACCEPTED);

        Meeting e1 = meeting(keys, "E1", me, narae, null, "마케팅 회고", MeetingStatus.ENDED, BASE.minusDays(1));
        invite(e1, me, HOST, ACCEPTED);
        minutes(e1, MinutesStatus.COMPLETED);
        Meeting e2 = meeting(keys, "E2", mate, null, "고객사 본사", "고객 피드백", MeetingStatus.ENDED,
                BASE.minusDays(2));
        invite(e2, mate, HOST, ACCEPTED);
        invite(e2, me, ATTENDEE, DECLINED);
        minutes(e2, MinutesStatus.PROCESSING);
        Meeting e3 = meeting(keys, "E3", mate, dasom, null, "스프린트 회고", MeetingStatus.ENDED, BASE.minusDays(3));
        invite(e3, mate, HOST, ACCEPTED);
        invite(e3, me, ATTENDEE, ACCEPTED);
        minutes(e3, MinutesStatus.FAILED);
        Meeting e4 = meeting(keys, "E4", mate, narae, null, "보안 점검", MeetingStatus.ENDED, BASE.minusDays(4));
        invite(e4, mate, HOST, ACCEPTED);
        invite(e4, me, ATTENDEE, CANCELED);
        minutes(e4, MinutesStatus.PENDING);
        // E4와 시작 일시가 같고, 회의록 행이 없어 요약 상태가 null이다
        Meeting e5 = meeting(keys, "E5", designer, null, "강남 스터디룸", "채용 인터뷰", MeetingStatus.ENDED,
                BASE.minusDays(4));
        invite(e5, designer, HOST, ACCEPTED);
        invite(e5, me, ATTENDEE, ACCEPTED);

        Meeting canceled = meeting(keys, "C1", me, garam, null, "취소된 워크숍", MeetingStatus.CANCELED,
                BASE.plusDays(5));
        invite(canceled, me, HOST, ACCEPTED);
        Meeting otherMeeting = meeting(keys, "X1", outsider, otherRoom, null, "다른 회사 회의", MeetingStatus.ENDED,
                BASE.minusDays(1));
        invite(otherMeeting, outsider, HOST, ACCEPTED);
        minutes(otherMeeting, MinutesStatus.COMPLETED);

        return new Fixture(keys, me.getId(), mate.getId(), designer.getId(), outsider.getId(),
                noOrganization.getId(), noDepartment.getId());
    }

    private Member member(String providerId, Organization organization, Department department) {
        Member member = Member.builder().provider(AuthProvider.KAKAO).providerId(providerId).name(providerId)
                .build();
        ReflectionTestUtils.setField(member, "organization", organization);
        ReflectionTestUtils.setField(member, "department", department);
        return member;
    }

    private MeetingRoom room(Organization organization, String name) {
        return MeetingRoom.builder().organization(organization).name(name).capacity(10).build();
    }

    private Meeting meeting(Map<Long, String> keys, String key, Member host, MeetingRoom room, String location,
            String title, MeetingStatus status, LocalDateTime startAt) {
        Meeting meeting = Meeting.builder().host(host).meetingRoom(room).location(location).title(title)
                .maxParticipants(10).startAt(startAt).endAt(startAt.plusHours(1)).build();
        ReflectionTestUtils.setField(meeting, "status", status);
        persist(meeting);
        keys.put(meeting.getId(), key);
        return meeting;
    }

    private void invite(Meeting meeting, Member member, ParticipantRole role, InviteStatus inviteStatus) {
        persist(MeetingParticipant.builder().meeting(meeting).member(member).role(role).inviteStatus(inviteStatus)
                .build());
    }

    private void minutes(Meeting meeting, MinutesStatus status) {
        Minutes minutes = Minutes.builder().meeting(meeting).build();
        ReflectionTestUtils.setField(minutes, "status", status);
        persist(minutes);
    }

    private <T> T persist(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    private record Fixture(Map<Long, String> keys, Long me, Long mate, Long designer, Long outsider,
            Long noOrganization, Long noDepartment) {

        String keyOf(Long meetingId) {
            return keys.get(meetingId);
        }
    }
}
