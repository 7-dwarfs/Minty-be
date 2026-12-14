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
import org.springframework.dao.IncorrectResultSizeDataAccessException;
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
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.organization;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.recording;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.room;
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
    @DisplayName("녹음 하나에서 참여자가 2명에서 6명으로 늘어도 완료 조회 SQL은 4번이다")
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
        assertThat(smallCount).isEqualTo(4L);
        assertThat(largeCount).isEqualTo(smallCount);
        assertMinutesView(smallResponse, small);
        assertMinutesView(largeResponse, large);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(largeCount);
    }

    @Test
    @DisplayName("H2의 회의별 전사 두 행은 임의 선택이나 병합 없이 단건 예외를 낸다")
    void findMeetingMinutes_duplicateTranscripts() {
        // given
        Fixture fixture = createFixture(2, "duplicate");
        Meeting meeting = entityManager.find(Meeting.class, fixture.meetingId());
        Recording duplicate = persist(recording(meeting, "recording/duplicate-extra.wav"));
        persist(transcript(duplicate, TranscriptStatus.DONE, "중복 전문"));
        entityManager.flush();
        entityManager.clear();

        // when & then
        assertThatThrownBy(() -> meetingMinutesService.findMeetingMinutes(fixture.meetingId(), fixture.hostId()))
                .isInstanceOf(IncorrectResultSizeDataAccessException.class)
                .hasRootCauseInstanceOf(org.hibernate.NonUniqueResultException.class);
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
        Recording recording = persist(recording(meeting, "recording/" + code + ".wav"));
        String content = "  " + code + " 첫 줄\n\n두 번째 줄\r\n마지막 줄  \n";
        persist(transcript(recording, TranscriptStatus.DONE, content));
        persist(minutes(meeting, MinutesStatus.COMPLETED, minutesDocument(),
                participants.get(count - 1)));
        return new Fixture(meeting.getId(), hostMember.getId(), count, content);
    }

    private void assertMinutesView(MeetingMinutesResponseDTO response, Fixture fixture) {
        assertThat(response.getMeeting().getRoomName()).isEqualTo("사내 회의실");
        assertThat(response.getMeeting().getLocation()).isNull();
        assertThat(response.getMeeting().getParticipants()).hasSize(fixture.count());
        assertThat(response.getTranscript().getStatus()).isEqualTo("DONE");
        assertThat(response.getTranscript().getContent()).isEqualTo(fixture.transcriptContent());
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

    private record Fixture(Long meetingId, Long hostId, int count, String transcriptContent) {
    }
}
