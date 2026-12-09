package sevendwarfs.minty.minty.meeting.entity;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.organization.entity.Organization;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.member;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MeetingConstraintTest {

    @Autowired
    private EntityManager entityManager;

    private Long hostId;
    private Long roomId;

    @BeforeEach
    void setUp() {
        Member host = member("constraint-host", "홍길동", null, MemberStatus.ACTIVE);
        Organization organization = Organization.create("예시 소속");
        MeetingRoom room = MeetingRoom.create(organization, "사내 회의실", 10);
        entityManager.persist(host);
        entityManager.persist(organization);
        entityManager.persist(room);
        entityManager.flush();
        hostId = host.getId();
        roomId = room.getId();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
            "장소 없음|false|NULL|10|15:00|ck_meetings_place",
            "회의실과 외부 장소 모두|true|4층|10|15:00|ck_meetings_place",
            "빈 외부 장소|false|'  '|10|15:00|ck_meetings_place",
            "최대 참여 인원 0|true|NULL|0|15:00|ck_meetings_max_participants",
            "종료가 시작과 같음|true|NULL|10|14:00|ck_meetings_time"
    })
    @DisplayName("DB의 CHECK 제약이 잘못된 회의를 막는다")
    void check(String name, boolean withRoom, String location, int maxParticipants, String endTime,
            String constraint) {
        // given
        String sql = "INSERT INTO meetings (host_id, meeting_room_id, title, location, max_participants,"
                + " start_at, end_at, status, created_at, updated_at) VALUES (" + hostId + ", "
                + (withRoom ? roomId : "NULL") + ", '주간 회의', "
                + (location == null ? "NULL" : "'" + location + "'") + ", " + maxParticipants
                + ", TIMESTAMP '2026-12-15 14:00:00', TIMESTAMP '2026-12-15 " + endTime + ":00',"
                + " 'SCHEDULED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)";

        // when & then
        assertThatThrownBy(() -> entityManager.createNativeQuery(sql).executeUpdate())
                .rootCause()
                .message()
                .containsIgnoringCase(constraint);
    }
}
