package sevendwarfs.minty.minty.meeting.entity;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.START_AT;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.member;

class MeetingTest {

    private final Member host = member("host", "홍길동", null, MemberStatus.ACTIVE);
    private final MeetingRoom room = MeetingRoom.create(null, "사내 회의실", 10);
    private final LocalDateTime endAt = START_AT.plusHours(1);

    @Test
    @DisplayName("내부 미팅은 사내 회의실만, 외부 미팅은 외부 장소만 채운다")
    void create_place() {
        // when
        Meeting internal = Meeting.create(host, room, "주간 회의", null, 10, START_AT, endAt, null,
                MeetingStatus.SCHEDULED);
        Meeting external = Meeting.create(host, null, "주간 회의", "본사 앞 카페", 4, START_AT, endAt, null,
                MeetingStatus.SCHEDULED);

        // then
        assertThat(internal.getMeetingRoom()).isSameAs(room);
        assertThat(internal.getLocation()).isNull();
        assertThat(external.getMeetingRoom()).isNull();
        assertThat(external.getLocation()).isEqualTo("본사 앞 카페");
        assertThat(external.getMaxParticipants()).isEqualTo(4);
    }

    @Test
    @DisplayName("장소가 없거나 사내 회의실과 외부 장소가 모두 있으면 만들 수 없다")
    void create_placeRequiredOnce() {
        assertThatIllegalArgumentException().isThrownBy(() -> Meeting.create(host, null, "주간 회의", null, 10,
                START_AT, endAt, null, MeetingStatus.SCHEDULED));
        assertThatIllegalArgumentException().isThrownBy(() -> Meeting.create(host, room, "주간 회의", "4층", 10,
                START_AT, endAt, null, MeetingStatus.SCHEDULED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("외부 장소는 빈 글자일 수 없다")
    void create_blankLocation(String location) {
        assertThatIllegalArgumentException().isThrownBy(() -> Meeting.create(host, null, "주간 회의", location, 10,
                START_AT, endAt, null, MeetingStatus.SCHEDULED));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("최대 참여 인원은 1명 이상이다")
    void create_maxParticipants(int maxParticipants) {
        assertThatIllegalArgumentException().isThrownBy(() -> Meeting.create(host, room, "주간 회의", null,
                maxParticipants, START_AT, endAt, null, MeetingStatus.SCHEDULED));
    }

    @Test
    @DisplayName("종료 시각은 시작 시각보다 뒤다")
    void create_time() {
        assertThatIllegalArgumentException().isThrownBy(() -> Meeting.create(host, room, "주간 회의", null, 10,
                START_AT, START_AT, null, MeetingStatus.SCHEDULED));
    }
}
