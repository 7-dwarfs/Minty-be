package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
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
import sevendwarfs.minty.minty.minutes.document.MinutesDocumentFactory;
import sevendwarfs.minty.minty.minutes.dto.MeetingRecordResponseDTO;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesRevision;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.entity.RevisionChangeType;
import sevendwarfs.minty.minty.organization.entity.Organization;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.transcript.entity.Transcript;
import sevendwarfs.minty.minty.transcript.entity.TranscriptSegment;
import sevendwarfs.minty.minty.transcript.entity.TranscriptStatus;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.START_AT;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.member;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.minutesDocument;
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
    @DisplayName("참여자와 발화가 2개에서 6개로 늘어도 SQL은 5번이다")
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
        assertThat(smallCount).isEqualTo(5L);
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

    @Test
    @DisplayName("AI 생성과 편집과 되돌리기 기록은 문서 스냅숏과 참여자를 보존한다")
    void persistRevisionSnapshots() {
        // given
        Fixture fixture = createFixture(2, "revisions");
        Minutes minutes = entityManager.createQuery(
                        "select m from Minutes m where m.meeting.id = :meetingId", Minutes.class)
                .setParameter("meetingId", fixture.meetingId()).getSingleResult();
        MeetingParticipant editor = entityManager.createQuery(
                        "select p from MeetingParticipant p where p.meeting.id = :meetingId and p.role = :role",
                        MeetingParticipant.class)
                .setParameter("meetingId", fixture.meetingId())
                .setParameter("role", ParticipantRole.HOST).getSingleResult();
        String original = minutes.getContent();
        String edited = new MinutesDocumentFactory(JsonMapper.builder().build())
                .create("수정한 요약", List.of(), List.of());
        MinutesRevision ai = persist(MinutesRevision.aiGenerated(minutes, original));

        // when
        MinutesRevision edit = persist(MinutesRevision.edit(minutes, 2, edited, editor));
        MinutesRevision restore = persist(MinutesRevision.restore(minutes, 3, original, editor, 1));
        entityManager.flush();
        entityManager.clear();
        MinutesRevision storedAi = entityManager.find(MinutesRevision.class, ai.getId());
        MinutesRevision storedEdit = entityManager.find(MinutesRevision.class, edit.getId());
        MinutesRevision storedRestore = entityManager.find(MinutesRevision.class, restore.getId());

        // then
        assertThat(storedAi.getRevisionNo()).isEqualTo(1);
        assertThat(storedAi.getChangeType()).isEqualTo(RevisionChangeType.AI_GENERATED);
        assertThat(storedAi.getEditor()).isNull();
        assertThat(storedAi.getContent()).isEqualTo(original);
        assertThat(storedAi.getRestoredFromRevisionNo()).isNull();
        assertThat(storedEdit.getRevisionNo()).isEqualTo(2);
        assertThat(storedEdit.getChangeType()).isEqualTo(RevisionChangeType.EDIT);
        assertThat(storedEdit.getEditor().getId()).isEqualTo(editor.getId());
        assertThat(storedEdit.getContent()).isEqualTo(edited);
        assertThat(storedRestore.getChangeType()).isEqualTo(RevisionChangeType.RESTORE);
        assertThat(storedRestore.getRestoredFromRevisionNo()).isEqualTo(1);
        assertThat(storedRestore.getContent()).isEqualTo(original);
        assertThat(storedRestore.getCreatedAt()).isNotNull();
        assertThat(storedRestore.getUpdatedAt()).isNotNull();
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
        persist(Minutes.create(meeting, MinutesStatus.DONE, minutesDocument(),
                participants.get(count - 1)));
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
        assertThat(response.getMinutes().getContent().isObject()).isTrue();
        assertThat(response.getMinutes().getContent().path("type").asString()).isEqualTo("doc");
        assertThat(response.getMinutes().getLastEditor().getName()).isEqualTo("김철수");
        assertThat(response.getMinutes().getUpdatedAt()).isNotNull();
        assertThat(response.getMinutes().getVersion()).isZero();
        assertThat(response.getViewer().getName()).isEqualTo("홍길동");
        assertThat(response.getViewer().isCanEdit()).isTrue();
    }

    private <T> T persist(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    private record Fixture(Long meetingId, Long hostId, int count, List<Long> recordingIds) {
    }
}

