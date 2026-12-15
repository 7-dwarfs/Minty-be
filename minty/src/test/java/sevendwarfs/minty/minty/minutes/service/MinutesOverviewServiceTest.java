package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.service.MinutesOverviewService.MinutesOverview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.organization;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.room;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.with;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class MinutesOverviewServiceTest {

    private static final LocalDateTime FAILED_AT = LocalDateTime.of(2026, 12, 15, 15, 10);
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 15, 16, 0);
    private static final MinutesOverview NO_MINUTES = new MinutesOverview(null, false);

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private MinutesOverviewService minutesOverviewService;

    @Test
    @DisplayName("여러 회의의 회의록 상태와 배포 여부를 SQL 한 번으로 읽고, 회의록이 없는 회의는 null과 false다")
    void findByMeetingIds_allStatesInOneQuery() {
        // given
        Fixture fixture = createFixture();
        Statistics statistics = resetStatistics();

        // when
        Map<Long, MinutesOverview> overviews = minutesOverviewService.findByMeetingIds(fixture.meetingIds());

        // then
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1L);
        assertThat(statistics.getEntityLoadCount()).isZero();
        assertThat(overviews).containsExactly(
                entry(fixture.scheduledId(), NO_MINUTES),
                entry(fixture.endedWithoutMinutesId(), NO_MINUTES),
                entry(fixture.pending().meetingId(), new MinutesOverview(MinutesStatus.PENDING, false)),
                entry(fixture.processing().meetingId(), new MinutesOverview(MinutesStatus.PROCESSING, false)),
                entry(fixture.failed().meetingId(), new MinutesOverview(MinutesStatus.FAILED, false)),
                entry(fixture.draft().meetingId(), new MinutesOverview(MinutesStatus.COMPLETED, false)),
                entry(fixture.published().meetingId(), new MinutesOverview(MinutesStatus.COMPLETED, true)));
    }

    @Test
    @DisplayName("현재 페이지의 일부 회의 ID만 넘기면 중복 ID는 한 번만 담고 넘기지 않은 회의 값은 담지 않는다")
    void findByMeetingIds_subsetWithDuplicates() {
        // given
        Fixture fixture = createFixture();
        List<Long> pageMeetingIds = List.of(fixture.published().meetingId(), fixture.scheduledId(),
                fixture.published().meetingId(), fixture.pending().meetingId(), fixture.scheduledId());
        Statistics statistics = resetStatistics();

        // when
        Map<Long, MinutesOverview> overviews = minutesOverviewService.findByMeetingIds(pageMeetingIds);

        // then
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1L);
        assertThat(overviews).containsExactly(
                entry(fixture.published().meetingId(), new MinutesOverview(MinutesStatus.COMPLETED, true)),
                entry(fixture.scheduledId(), NO_MINUTES),
                entry(fixture.pending().meetingId(), new MinutesOverview(MinutesStatus.PENDING, false)));
    }

    @Test
    @DisplayName("빈 목록, null, null만 담긴 목록을 넘기면 SQL 없이 빈 Map을 돌려준다")
    void findByMeetingIds_emptyInput() {
        // given
        Statistics statistics = resetStatistics();

        // when
        Map<Long, MinutesOverview> fromEmpty = minutesOverviewService.findByMeetingIds(List.of());
        Map<Long, MinutesOverview> fromNull = minutesOverviewService.findByMeetingIds(null);
        Map<Long, MinutesOverview> fromNullIds =
                minutesOverviewService.findByMeetingIds(Arrays.asList((Long) null, null));

        // then
        assertThat(fromEmpty).isEmpty();
        assertThat(fromNull).isEmpty();
        assertThat(fromNullIds).isEmpty();
        assertThat(statistics.getPrepareStatementCount()).isZero();
    }

    @Test
    @DisplayName("같은 회의를 배포하기 전에는 false, 배포한 뒤에는 true로 읽는다")
    void findByMeetingIds_beforeAndAfterPublish() {
        // given
        Fixture fixture = createFixture();
        List<Long> draftMeetingIds = List.of(fixture.draft().meetingId());
        resetStatistics();

        // when
        Map<Long, MinutesOverview> beforePublish = minutesOverviewService.findByMeetingIds(draftMeetingIds);
        publish(fixture.draft());
        Statistics statistics = resetStatistics();
        Map<Long, MinutesOverview> afterPublish = minutesOverviewService.findByMeetingIds(draftMeetingIds);

        // then
        assertThat(beforePublish).containsExactly(
                entry(fixture.draft().meetingId(), new MinutesOverview(MinutesStatus.COMPLETED, false)));
        assertThat(afterPublish).containsExactly(
                entry(fixture.draft().meetingId(), new MinutesOverview(MinutesStatus.COMPLETED, true)));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1L);
    }

    // 회의록 행이 없는 회의 두 개와 상태별 회의록이 있는 종료 회의 다섯 개를 만든다.
    private Fixture createFixture() {
        Organization organization = persist(organization("예시 소속"));
        MeetingRoom room = persist(room(organization, "사내 회의실", 10));
        Member host = persist(member("overview-host", "홍길동", null, MemberStatus.ACTIVE));
        Long scheduledId = persist(meeting(host, room, MeetingStatus.SCHEDULED)).getId();
        Long endedWithoutMinutesId = persist(meeting(host, room, MeetingStatus.ENDED)).getId();
        return new Fixture(scheduledId, endedWithoutMinutesId,
                persistMinutes(host, room, MinutesStatus.PENDING, false),
                persistMinutes(host, room, MinutesStatus.PROCESSING, false),
                persistMinutes(host, room, MinutesStatus.FAILED, false),
                persistMinutes(host, room, MinutesStatus.COMPLETED, false),
                persistMinutes(host, room, MinutesStatus.COMPLETED, true));
    }

    // 운영 DB의 CHECK 제약과 같게 FAILED에는 실패 시각을, 배포에는 COMPLETED와 배포자를 함께 둔다.
    private CreatedMinutes persistMinutes(Member host, MeetingRoom room, MinutesStatus status, boolean published) {
        Meeting meeting = persist(meeting(host, room, MeetingStatus.ENDED));
        MeetingParticipant hostParticipant = persist(
                participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED));
        String content = status == MinutesStatus.COMPLETED ? minutesDocument() : null;
        Minutes minutes = minutes(meeting, status, content, null);
        if (status == MinutesStatus.FAILED) {
            with(minutes, "failedAt", FAILED_AT);
        }
        if (published) {
            with(minutes, "publishedAt", PUBLISHED_AT);
            with(minutes, "publishedBy", hostParticipant);
        }
        persist(minutes);
        return new CreatedMinutes(meeting.getId(), minutes.getId(), hostParticipant.getId());
    }

    private void publish(CreatedMinutes created) {
        Minutes minutes = entityManager.find(Minutes.class, created.minutesId());
        with(minutes, "publishedAt", PUBLISHED_AT);
        with(minutes, "publishedBy", entityManager.getReference(MeetingParticipant.class,
                created.hostParticipantId()));
        entityManager.flush();
        entityManager.clear();
    }

    // 이미 메모리에 있는 엔티티 때문에 SQL 수가 가려지지 않도록 영속성 컨텍스트와 통계를 비운다.
    private Statistics resetStatistics() {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        return statistics;
    }

    private <T> T persist(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    private record Fixture(Long scheduledId, Long endedWithoutMinutesId, CreatedMinutes pending,
            CreatedMinutes processing, CreatedMinutes failed, CreatedMinutes draft, CreatedMinutes published) {

        List<Long> meetingIds() {
            return List.of(scheduledId, endedWithoutMinutesId, pending.meetingId(), processing.meetingId(),
                    failed.meetingId(), draft.meetingId(), published.meetingId());
        }
    }

    private record CreatedMinutes(Long meetingId, Long minutesId, Long hostParticipantId) {
    }
}
