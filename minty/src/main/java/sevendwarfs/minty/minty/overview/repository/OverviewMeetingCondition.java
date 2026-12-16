package sevendwarfs.minty.minty.overview.repository;

import sevendwarfs.minty.minty.overview.dto.OverviewSort;

/**
 * 회의 목록 한 탭의 조회 조건입니다.
 * - scopeId는 전체 탭이면 회사 ID, 부서 탭이면 부서 ID이고 내 회의 탭에서는 쓰지 않습니다.
 * - memberId는 로그인 회원 ID로, 내 역할과 미참석 필터와 역할 정렬의 기준입니다.
 */
public record OverviewMeetingCondition(Scope scope, Long scopeId, Long memberId, boolean absentOnly,
        OverviewSort sort) {

    public enum Scope {
        ORGANIZATION,
        DEPARTMENT,
        MINE
    }

    public static OverviewMeetingCondition organization(Long organizationId, Long memberId, boolean absentOnly,
            OverviewSort sort) {
        return new OverviewMeetingCondition(Scope.ORGANIZATION, organizationId, memberId, absentOnly, sort);
    }

    public static OverviewMeetingCondition department(Long departmentId, Long memberId, boolean absentOnly,
            OverviewSort sort) {
        return new OverviewMeetingCondition(Scope.DEPARTMENT, departmentId, memberId, absentOnly, sort);
    }

    public static OverviewMeetingCondition mine(Long memberId, boolean absentOnly, OverviewSort sort) {
        return new OverviewMeetingCondition(Scope.MINE, null, memberId, absentOnly, sort);
    }
}
