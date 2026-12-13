package sevendwarfs.minty.minty.minutes.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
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
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.minutes.dto.MeetingMinutesResponseDTO;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.entity.Transcript;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.organization;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.recording;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.room;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.segment;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.transcript;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class MeetingMinutesQueryCountTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private MeetingMinutesService meetingMinutesService;

    @Test
    @DisplayName("참여자와 발화가 2개에서 6개로 늘어도 SQL은 5번이다")
    void findMeetingMinutes_constantQueryCount() {
        // given
        Fixture small = createFixture(2, "small");
        Fixture large = createFixture(6, "large");
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // when
        statistics.clear();
        MeetingMinutesResponseDTO smallResponse =
                meetingMinutesService.findMeetingMinutes(small.meetingId(), small.hostId());
        long smallCount = statistics.getPrepareStatementCount();
        entityManager.clear();
        statistics.clear();
        MeetingMinutesResponseDTO largeResponse =
                meetingMinutesService.findMeetingMinutes(large.meetingId(), large.hostId());
        long largeCount = statistics.getPrepareStatementCount();

        // then
        assertThat(smallCount).isEqualTo(5L);
        assertThat(largeCount).isEqualTo(smallCount);
        assertMinutesView(smallResponse, small);
        assertMinutesView(largeResponse, large);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(largeCount);
    }

    private Fixture createFixture(int count, String code) {
        Organization organization = persist(organization("예시 소속 " + code));
        MeetingRoom room = persist(room(organization, "사내 회의실", 10));
        Member hostMember = persist(member(code + "-host", "홍길동", null, MemberStatus.ACTIVE));
        Meeting meeting = persist(meeting(hostMember, room, MeetingStatus.ENDED));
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
            Recording recording = persist(recording(meeting, "recording/" + code + recordingIndex + ".wav"));
            recordingIds.add(recording.getId());
            Transcript transcript = persist(transcript(recording, TranscriptStatus.DONE));
            for (int index = count - 1; index >= 0; index--) {
                persist(segment(transcript, index * 1000, (index + 1) * 1000, "진행 상황 공유"));
            }
        }
        persist(minutes(meeting, MinutesStatus.COMPLETED, minutesDocument(),
                participants.get(count - 1)));
        return new Fixture(meeting.getId(), hostMember.getId(), count, recordingIds);
    }

    private void assertMinutesView(MeetingMinutesResponseDTO response, Fixture fixture) {
        assertThat(response.getMeeting().getRoomName()).isEqualTo("사내 회의실");
        assertThat(response.getMeeting().getLocation()).isNull();
        assertThat(response.getMeeting().getParticipants()).hasSize(fixture.count());
        assertThat(response.getTranscript().getStatus()).isEqualTo("DONE");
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
