package sevendwarfs.minty.minty.overview.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.overview.dto.OverviewSort;
import sevendwarfs.minty.minty.overview.dto.OverviewSortDirection;

/**
 * 회의 목록 세 탭을 필터 → 정렬 → 페이지 순서로 DB에서 처리합니다.
 * - 정렬 열마다 ORDER BY가 달라 JPQL을 조립합니다. 요청 문자열은 넣지 않고 아래에 정해 둔 식만 고릅니다.
 * - 기본 순서는 내 회의(진행 중 → 예약)가 맨 위이고, 열 정렬은 모든 진행 중 회의를 맨 위에 고정합니다.
 * - 로그인 회원의 참여자 행(회의·회원 유일 키)과 회의록(회의당 하나)은 left join이라 행이 늘지 않고,
 *   회의실은 fetch join이라 페이지의 회의마다 추가 조회(N+1)를 하지 않습니다.
 * - 정렬과 미참석 필터의 내 역할 식은 서비스의 내 역할 규칙(개설한 호스트 → 수락한 참여자 → 없음)과 같습니다.
 * - 검색어는 탭 범위와 함께 거는 조건이라 다른 회사 회의는 나오지 않고, 참여자는 exists로 찾아 회의가 겹치지 않습니다.
 * - 부서 회의 여부, 주최자 이름, 수락한 참여자 이름도 같은 목록 쿼리 한 번에 읽습니다(SQL 수가 늘지 않음).
 *   필터·정렬·페이지는 안쪽 파생 테이블이 정렬한 회의 ID에 limit/offset을 적용해 끝내고,
 *   바깥에서 수락한 참여자를 left join한 뒤 Java에서 회의별로 묶으므로 참여자 수가 페이지 크기를 바꾸지 않습니다.
 *   이름은 검색어 조건과 같은 대상(로그인 회원과 같은 회사 회원)만 담아 다른 회사 회원의 이름은 나가지 않고,
 *   문자열로 합치지 않아 이름이 잘리지 않습니다.
 */
@RequiredArgsConstructor
public class OverviewMeetingQueryRepositoryImpl implements OverviewMeetingQueryRepository {

    private static final String IS_HOST = "m.host.id = :memberId";
    private static final String IS_ACCEPTED = "mp.inviteStatus = " + literal(InviteStatus.ACCEPTED);
    private static final String IS_IN_PROGRESS = "m.status = " + literal(MeetingStatus.IN_PROGRESS);
    private static final String IS_SCHEDULED = "m.status = " + literal(MeetingStatus.SCHEDULED);
    // 내 회의: 내 역할이 있는 회의(개설한 호스트이거나 초대를 수락한 회의)
    private static final String IS_MINE = "(" + IS_HOST + " or " + IS_ACCEPTED + ")";

    private static final String MY_PARTICIPANT_JOIN =
            " left join MeetingParticipant mp on mp.meeting = m and mp.member.id = :memberId";
    // 안쪽: 필터·정렬을 마친 회의 ID에 limit/offset을 적용한다. pos는 같은 정렬의 순번이라 바깥에서 순서를 되살린다.
    private static final String PAGE_IDS_HEAD = "select m.id as id, row_number() over (order by %s) as pos"
            + " from Meeting m left join m.meetingRoom r" + MY_PARTICIPANT_JOIN
            + " left join Minutes mi on mi.meeting = m";
    private static final String PAGE_IDS_TAIL = " limit :pageSize offset :pageOffset";
    private static final String SELECT_COUNT = "select count(m) from Meeting m" + MY_PARTICIPANT_JOIN;

    // 기본 순서: 내 진행 중 → 내 예약 → 다른 사람의 진행 중 → 다른 사람의 예약 → 종료(역할 무관) → 회의 ID 오름차순.
    // 진행 중·종료는 시작 최신순, 예약은 시작이 가까운 순이다.
    // 같은 묶음 안에서는 두 시작 일시 식 중 하나에만 값이 있어 묶음마다 방향이 달라진다.
    private static final String DEFAULT_ORDER =
            "case when " + IS_IN_PROGRESS + " and " + IS_MINE + " then 0"
                    + " when " + IS_SCHEDULED + " and " + IS_MINE + " then 1"
                    + " when " + IS_IN_PROGRESS + " then 2"
                    + " when " + IS_SCHEDULED + " then 3 else 4 end asc"
                    + ", case when " + IS_SCHEDULED + " then m.startAt end asc"
                    + ", case when m.status <> " + literal(MeetingStatus.SCHEDULED) + " then m.startAt end desc"
                    + ", m.id asc";

    // 열 정렬에서도 진행 중 회의 묶음을 맨 위에 고정한다.
    private static final String IN_PROGRESS_FIRST = "case when " + IS_IN_PROGRESS + " then 0 else 1 end asc";

    // 내 역할: 주최자 → 참여자 → 없음. 내림차순은 참여자 → 주최자이고 없음은 항상 마지막이다.
    private static final String ROLE_RANK_ASC =
            "case when " + IS_HOST + " then 0 when " + IS_ACCEPTED + " then 1 else 2 end";
    private static final String ROLE_RANK_DESC =
            "case when " + IS_HOST + " then 1 when " + IS_ACCEPTED + " then 0 else 2 end";

    // 상태: 진행 중 → 예약됨 → 종료이고, 종료 안에서는 요약 대기(PENDING·회의록 없음) → 요약 중 → 완료 → 실패
    private static final String STATUS_RANK =
            "case when " + IS_IN_PROGRESS + " then 0 when " + IS_SCHEDULED + " then 1"
                    + " when mi.status = " + literal(MinutesStatus.PROCESSING) + " then 3"
                    + " when mi.status = " + literal(MinutesStatus.COMPLETED) + " then 4"
                    + " when mi.status = " + literal(MinutesStatus.FAILED) + " then 5 else 2 end";

    // 작업: 일정 보기(예약됨) → 회의실 입장(진행 중) → 없음(종료). 내림차순도 없음은 마지막이다.
    private static final String ACTION_RANK_ASC =
            "case when " + IS_SCHEDULED + " then 0 when " + IS_IN_PROGRESS + " then 1 else 2 end";
    private static final String ACTION_RANK_DESC =
            "case when " + IS_IN_PROGRESS + " then 0 when " + IS_SCHEDULED + " then 1 else 2 end";

    // 장소 표시 문자열: 사내 회의실이면 회의실 이름, 외부 장소면 장소 이름 (DB CHECK로 둘 중 하나만 있다)
    private static final String PLACE = "coalesce(r.name, m.location)";

    // 검색: 회의명, 개설한 회원 이름, 초대를 수락한 참여자 이름 중 하나에 검색어가 들어 있는 회의 (대소문자 무시).
    // 이름은 로그인 회원과 같은 회사 회원만 찾아 다른 회사 사람의 참여 여부가 드러나지 않게 한다.
    private static final char LIKE_ESCAPE = '!';
    private static final String CONTAINS_KEYWORD = " like lower(:keyword) escape '" + LIKE_ESCAPE + "'";
    private static final String MY_ORGANIZATION = "(select v.organization.id from Member v where v.id = :memberId)";
    private static final String MATCHES_KEYWORD = "(lower(m.title)" + CONTAINS_KEYWORD
            + " or (m.host.organization.id = " + MY_ORGANIZATION + " and lower(m.host.name)" + CONTAINS_KEYWORD + ")"
            + " or exists (select kp.id from MeetingParticipant kp where kp.meeting = m"
            + " and kp.inviteStatus = " + literal(InviteStatus.ACCEPTED)
            + " and kp.member.organization.id = " + MY_ORGANIZATION
            + " and lower(kp.member.name)" + CONTAINS_KEYWORD + "))";

    // 로그인 회원의 부서. 부서가 없으면 null이라 어떤 부서 비교도 참이 되지 않는다.
    private static final String MY_DEPARTMENT = "(select v.department.id from Member v where v.id = :memberId)";
    // 바깥: 페이지의 회의 행에 부서 여부와 같은 회사 주최자 이름을 채우고, 수락한 같은 회사 참여자를 left join한다.
    // 참여자 이름은 초대한 순서(참여자 ID)로 읽고, 다른 회사·이름 없는 참여자는 이름이 null이라 Java에서 뺀다.
    private static final String SELECT_ROWS = "select m, m.host.id, mp.inviteStatus, mi.status,"
            + " case when mi.publishedAt is not null then true else false end,"
            + " case when exists (select p.id from MeetingParticipant p where p.meeting = m"
            + " and p.member.department.id = " + MY_DEPARTMENT + ") then true else false end,"
            + " case when h.organization.id = " + MY_ORGANIZATION + " then h.name end, am.name"
            + " from Meeting m join (%s) pg on pg.id = m.id join m.host h left join fetch m.meetingRoom r"
            + MY_PARTICIPANT_JOIN + " left join Minutes mi on mi.meeting = m"
            + " left join MeetingParticipant kp on kp.meeting = m and kp.inviteStatus = "
            + literal(InviteStatus.ACCEPTED)
            + " left join Member am on am.id = kp.member.id and am.organization.id = " + MY_ORGANIZATION
            + " order by pg.pos, kp.id";

    private final EntityManager entityManager;

    @Override
    public Page<OverviewMeetingRow> findAllOverviewRows(OverviewMeetingCondition condition, Pageable pageable) {
        String where = where(condition);
        TypedQuery<Long> countQuery = bind(entityManager.createQuery(SELECT_COUNT + where, Long.class), condition);
        // JPA의 시작 위치는 int라 그보다 먼 페이지는 내용 없이 합계만 돌려준다.
        if (pageable.getOffset() > Integer.MAX_VALUE) {
            return new PageImpl<>(List.of(), pageable, countQuery.getSingleResult());
        }
        List<OverviewMeetingRow> rows = findPageRows(condition, pageable, where);
        return PageableExecutionUtils.getPage(rows, pageable, () -> countQuery.getSingleResult());
    }

    private static String where(OverviewMeetingCondition condition) {
        StringBuilder where = new StringBuilder(" where m.status <> ").append(literal(MeetingStatus.CANCELED));
        // 전체·부서는 #118의 범위(그 회사·부서 회원이 초대 상태와 관계없이 참여자로 있는 회의)를 그대로 쓴다.
        switch (condition.scope()) {
            case ORGANIZATION -> where.append(" and exists (select p.id from MeetingParticipant p")
                    .append(" where p.meeting = m and p.member.organization.id = :scopeId)");
            case DEPARTMENT -> where.append(" and exists (select p.id from MeetingParticipant p")
                    .append(" where p.meeting = m and p.member.department.id = :scopeId)");
            case MINE -> where.append(" and ").append(IS_MINE);
        }
        if (condition.absentOnly()) {
            // 미참석: 개설한 호스트도 수락한 참여자도 아닌 회의 (초대 대기·거절·초대 취소·미초대)
            where.append(" and m.host.id <> :memberId and (mp.inviteStatus is null or mp.inviteStatus <> ")
                    .append(literal(InviteStatus.ACCEPTED)).append(")");
        }
        if (condition.keyword() != null) {
            where.append(" and ").append(MATCHES_KEYWORD);
        }
        return where.toString();
    }

    private static String orderBy(OverviewSort sort) {
        if (sort.isDefault()) {
            return " order by " + DEFAULT_ORDER;
        }
        // 진행 중 묶음과 나머지(예약됨·종료) 묶음 안에서 각각 고른 열로 정렬하고,
        // 동률은 기본 순서로 정해 페이지를 넘겨도 순서가 이어진다.
        return " order by " + IN_PROGRESS_FIRST + ", " + primaryOrder(sort) + ", " + DEFAULT_ORDER;
    }

    private static String primaryOrder(OverviewSort sort) {
        boolean ascending = sort.direction() == OverviewSortDirection.ASC;
        String direction = ascending ? " asc" : " desc";
        return switch (sort.key()) {
            case TITLE -> "m.title" + direction;
            case LOCATION -> PLACE + direction;
            case START_AT -> "m.startAt" + direction;
            case MEETING_STATUS -> STATUS_RANK + direction;
            // 빈 값을 방향과 관계없이 마지막에 두려고 방향마다 순위 식을 따로 두고 오름차순으로 정렬한다.
            case MY_ROLE -> (ascending ? ROLE_RANK_ASC : ROLE_RANK_DESC) + " asc";
            case ACTION -> (ascending ? ACTION_RANK_ASC : ACTION_RANK_DESC) + " asc";
        };
    }

    private static <T> TypedQuery<T> bind(TypedQuery<T> query, OverviewMeetingCondition condition) {
        query.setParameter("memberId", condition.memberId());
        if (condition.scope() != OverviewMeetingCondition.Scope.MINE) {
            query.setParameter("scopeId", condition.scopeId());
        }
        if (condition.keyword() != null) {
            query.setParameter("keyword", "%" + escapeLike(condition.keyword()) + "%");
        }
        return query;
    }

    // 검색어 속 %, _와 이스케이프 문자를 글자 그대로 찾도록 이스케이프 문자를 앞에 붙인다.
    private static String escapeLike(String keyword) {
        String escape = String.valueOf(LIKE_ESCAPE);
        return keyword.replace(escape, escape + escape).replace("%", escape + "%").replace("_", escape + "_");
    }

    // 한 번의 쿼리로 읽은 행을 순서를 지키며 회의별로 묶는다. 한 회의의 행은 수락한 참여자 수만큼 늘어난다.
    private List<OverviewMeetingRow> findPageRows(OverviewMeetingCondition condition, Pageable pageable,
            String where) {
        String orderBy = orderBy(condition.sort());
        String pageIds = PAGE_IDS_HEAD.formatted(orderBy.substring(" order by ".length())) + where + orderBy
                + PAGE_IDS_TAIL;
        List<Object[]> results = bind(entityManager.createQuery(SELECT_ROWS.formatted(pageIds), Object[].class),
                condition)
                .setParameter("pageSize", pageable.getPageSize())
                .setParameter("pageOffset", (int) pageable.getOffset())
                .getResultList();
        Map<Long, OverviewMeetingRow> rows = new LinkedHashMap<>();
        Map<Long, List<String>> attendeeNames = new HashMap<>();
        for (Object[] result : results) {
            Meeting meeting = (Meeting) result[0];
            rows.computeIfAbsent(meeting.getId(), id -> new OverviewMeetingRow(meeting, (Long) result[1],
                    (InviteStatus) result[2], (MinutesStatus) result[3], (Boolean) result[4], (Boolean) result[5],
                    (String) result[6], List.of()));
            if (result[7] != null) {
                attendeeNames.computeIfAbsent(meeting.getId(), id -> new ArrayList<>()).add((String) result[7]);
            }
        }
        return rows.values().stream().map(row -> new OverviewMeetingRow(row.meeting(), row.hostId(),
                row.myInviteStatus(), row.minuteStatus(), row.minutesPublished(), row.inMyDepartment(),
                row.hostName(), attendeeNames.getOrDefault(row.meeting().getId(), List.of()))).toList();
    }

    // JPQL은 enum 값을 패키지까지 쓴 이름으로 비교한다. enum에서 이름을 만들어 오타를 막는다.
    private static String literal(Enum<?> value) {
        return value.getDeclaringClass().getName() + "." + value.name();
    }
}
