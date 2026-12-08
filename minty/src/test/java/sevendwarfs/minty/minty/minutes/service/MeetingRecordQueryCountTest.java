package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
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
import sevendwarfs.minty.minty.meeting.entity.MeetingType;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesActionItem;
import sevendwarfs.minty.minty.minutes.entity.MinutesDecision;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.organization.entity.Organization;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.transcript.entity.Transcript;
import sevendwarfs.minty.minty.transcript.entity.TranscriptSegment;
import sevendwarfs.minty.minty.transcript.entity.TranscriptStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.START_AT;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.member;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.participant;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class MeetingRecordQueryCountTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private MeetingRecordService meetingRecordService;

    @Test
    @DisplayName("참여자와 발화와 회의록 항목이 2개에서 6개로 늘어도 SQL은 7번이다")
    void findMeetingRecord_constantQueryCount() {
        // given
        Fixture small = createFixture(2, "small");
        Fixture large = createFixture(6, "large");
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // when
        statistics.clear();
        MeetingRecordResponseDTO smallResponse =
                meetingRecordService.findMeetingRecord(small.meetingId(), small.hostId());
        long smallCount = statistics.getPrepareStatementCount();
        entityManager.clear();
        statistics.clear();
        MeetingRecordResponseDTO largeResponse =
                meetingRecordService.findMeetingRecord(large.meetingId(), large.hostId());
        long largeCount = statistics.getPrepareStatementCount();

        // then
        assertThat(smallCount).isEqualTo(7L);
        assertThat(largeCount).isEqualTo(smallCount);
        assertRecord(smallResponse, small);
        assertRecord(largeResponse, large);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(largeCount);
    }

    @Test
    @DisplayName("JPA 감사 시각은 한국 시간으로 저장되고 초기 회의록 버전은 0이다")
    void auditTimeAndInitialVersion() {
        // given
        LocalDateTime before = LocalDateTime.now(ZoneId.of("Asia/Seoul")).minusSeconds(1);

        // when
        Fixture fixture = createFixture(2, "audit");
        entityManager.flush();
        entityManager.clear();
        Meeting persisted = entityManager.find(Meeting.class, fixture.meetingId());
        Minutes minutes = entityManager.createQuery(
                        "select m from Minutes m where m.meeting.id = :meetingId", Minutes.class)
                .setParameter("meetingId", fixture.meetingId()).getSingleResult();

        // then
        LocalDateTime after = LocalDateTime.now(ZoneId.of("Asia/Seoul")).plusSeconds(1);
        assertThat(persisted.getCreatedAt()).isBetween(before, after);
        assertThat(persisted.getUpdatedAt()).isBetween(before, after);
        assertThat(minutes.getCreatedAt()).isBetween(before, after);
        assertThat(minutes.getUpdatedAt()).isBetween(before, after);
        assertThat(minutes.getVersion()).isZero();
    }

    private Fixture createFixture(int count, String code) {
        Organization organization = persist(Organization.create("예시 소속 " + code, code + ".example.com"));
        MeetingRoom room = persist(MeetingRoom.create(organization, "사내 회의실", 10));
        Member hostMember = persist(member(code + "-host", "홍길동", null, MemberStatus.ACTIVE));
        Meeting meeting = persist(Meeting.create(hostMember, room, MeetingType.OFFLINE, "주간 회의", code,
                "4층", START_AT, START_AT.plusHours(1), "진행 상황 공유", MeetingStatus.ENDED));
        MeetingParticipant host = persist(
                participant(meeting, hostMember, ParticipantRole.HOST, InviteStatus.ACCEPTED));
        List<MeetingParticipant> participants = new ArrayList<>();
        participants.add(host);
        for (int index = 1; index < count; index++) {
            Member attendee = persist(member(code + "-attendee-" + index, "김철수", null, MemberStatus.ACTIVE));
            participants.add(persist(
                    participant(meeting, attendee, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED)));
        }
        List<Long> recordingIds = new ArrayList<>();
        for (int recordingIndex = 0; recordingIndex < 2; recordingIndex++) {
            Recording recording = persist(Recording.create(meeting, "recording/" + code + recordingIndex + ".wav", 60));
            recordingIds.add(recording.getId());
            Transcript transcript = persist(Transcript.create(recording, TranscriptStatus.DONE));
            for (int index = count - 1; index >= 0; index--) {
                persist(TranscriptSegment.create(transcript, participants.get(index), "SPEAKER_" + index,
                        index * 1000, (index + 1) * 1000, "진행 상황 공유"));
            }
        }
        Minutes minutes = persist(Minutes.create(meeting, MinutesStatus.DONE, "핵심 요약",
                participants.get(count - 1)));
        for (int index = count - 1; index >= 0; index--) {
            persist(MinutesDecision.create(minutes, "결정 사항 " + index, index));
            persist(MinutesActionItem.create(minutes, "실행 과제 " + index, participants.get(index), "AI 이름",
                    LocalDate.of(2026, 12, 20), index));
        }
        return new Fixture(meeting.getId(), hostMember.getId(), count, recordingIds);
    }

    private void assertRecord(MeetingRecordResponseDTO response, Fixture fixture) {
        assertThat(response.getMeeting().getRoomName()).isEqualTo("사내 회의실");
        assertThat(response.getMeeting().getMeetingType()).isEqualTo(MeetingType.OFFLINE);
        assertThat(response.getMeeting().getParticipants()).hasSize(fixture.count());
        assertThat(response.getTranscript().getStatus()).isEqualTo(TranscriptStatus.DONE);
        assertThat(response.getTranscript().getSegments()).hasSize(fixture.count() * 2);
        List<Integer> expectedOrder = new ArrayList<>();
        for (Long recordingId : fixture.recordingIds()) {
            for (int index = 0; index < fixture.count(); index++) {
                int position = expectedOrder.size();
                assertThat(response.getTranscript().getSegments().get(position).getRecordingId())
                        .isEqualTo(recordingId);
                expectedOrder.add(index * 1000);
            }
        }
        assertThat(response.getTranscript().getSegments()).extracting(segment -> segment.getStartMs())
                .containsExactlyElementsOf(expectedOrder);
        assertThat(response.getMinutes().getDecisions()).hasSize(fixture.count());
        assertThat(response.getMinutes().getActionItems()).hasSize(fixture.count());
        assertThat(response.getMinutes().getDecisions()).extracting(decision -> decision.getSortOrder())
                .isSorted();
        assertThat(response.getMinutes().getActionItems()).extracting(item -> item.getSortOrder()).isSorted();
        assertThat(response.getMinutes().getLastEditor().getName()).isEqualTo("김철수");
        assertThat(response.getMinutes().getUpdatedAt()).isNotNull();
        assertThat(response.getMinutes().getVersion()).isZero();
    }

    private <T> T persist(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    private record Fixture(Long meetingId, Long hostId, int count, List<Long> recordingIds) {
    }
}

