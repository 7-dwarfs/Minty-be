package sevendwarfs.minty.minty.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MeetingRoomRepositoryTest {

    private static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 20, 14, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2026, 12, 20, 15, 0);

    @Autowired
    private MeetingRoomRepository meetingRoomRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("소속의 회의실만 이름순으로 조회한다")
    void findsRoomsByOrganization() {
        // given
        Organization organization = saveOrganization("민티");
        Organization otherOrganization = saveOrganization("다른 회사");
        MeetingRoom smallRoom = saveRoom(organization, "소회의실");
        MeetingRoom largeRoom = saveRoom(organization, "대회의실");
        saveRoom(otherOrganization, "다른 회사 회의실");
        entityManager.clear();

        // when
        List<MeetingRoom> rooms = meetingRoomRepository.findByOrganizationIdOrderByNameAsc(organization.getId());

        // then
        assertThat(rooms).extracting(MeetingRoom::getId).containsExactly(largeRoom.getId(), smallRoom.getId());
    }

    @Test
    @DisplayName("시간이 겹치고 취소되지 않은 회의가 있는 소속 회의실 ID만 조회한다")
    void findsBookedRoomIds() {
        // given
        Organization organization = saveOrganization("민티");
        Organization otherOrganization = saveOrganization("다른 회사");
        Member host = saveMember();
        MeetingRoom overlappingRoom = saveRoom(organization, "겹치는 회의실");
        MeetingRoom canceledRoom = saveRoom(organization, "취소된 회의실");
        MeetingRoom touchingRoom = saveRoom(organization, "맞닿는 회의실");
        MeetingRoom otherOrganizationRoom = saveRoom(otherOrganization, "다른 회사 회의실");
        saveMeeting(host, overlappingRoom, START_AT.plusMinutes(30), END_AT.plusMinutes(30));
        saveMeeting(host, canceledRoom, START_AT, END_AT).cancel();
        // 끝나는 시각과 시작 시각이 같으면 겹치지 않는다
        saveMeeting(host, touchingRoom, END_AT, END_AT.plusHours(1));
        saveMeeting(host, otherOrganizationRoom, START_AT, END_AT);
        entityManager.flush();
        entityManager.clear();

        // when
        Set<Long> bookedRoomIds = meetingRoomRepository.findBookedRoomIds(organization.getId(), START_AT, END_AT);

        // then
        assertThat(bookedRoomIds).containsExactly(overlappingRoom.getId());
    }

    private Organization saveOrganization(String name) {
        Organization organization = Organization.builder().name(name).build();
        entityManager.persist(organization);
        return organization;
    }

    private MeetingRoom saveRoom(Organization organization, String name) {
        MeetingRoom meetingRoom = MeetingRoom.builder().organization(organization).name(name).capacity(6).build();
        entityManager.persist(meetingRoom);
        return meetingRoom;
    }

    private Member saveMember() {
        Member member = Member.builder().provider(AuthProvider.KAKAO).providerId("host").name("주최자").build();
        entityManager.persist(member);
        return member;
    }

    private Meeting saveMeeting(Member host, MeetingRoom meetingRoom, LocalDateTime startAt, LocalDateTime endAt) {
        Meeting meeting = Meeting.builder()
            .host(host)
            .meetingRoom(meetingRoom)
            .title("회의")
            .maxParticipants(4)
            .startAt(startAt)
            .endAt(endAt)
            .build();
        entityManager.persist(meeting);
        return meeting;
    }
}
