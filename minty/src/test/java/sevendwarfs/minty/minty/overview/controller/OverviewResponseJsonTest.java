package sevendwarfs.minty.minty.overview.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingStatus;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.overview.dto.MeetingOverviewResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 목록 응답이 JSON으로 나갈 때의 필드 이름과 타입을 확인한다. 컨트롤러는 이 객체를 그대로 돌려준다.
class OverviewResponseJsonTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("목록 행은 minutesPublished를 null 없는 JSON 불리언으로 돌려준다")
    void minutesPublished_json() {
        // given
        MeetingOverviewResponse published = MeetingOverviewResponse.from(meeting(10L), MinutesStatus.COMPLETED,
                true, null);
        MeetingOverviewResponse unpublished = MeetingOverviewResponse.from(meeting(11L), MinutesStatus.COMPLETED,
                false, null);
        MeetingOverviewResponse noMinutes = MeetingOverviewResponse.from(meeting(12L), null, false, null);

        // when
        JsonNode publishedJson = jsonMapper.valueToTree(published);
        JsonNode unpublishedJson = jsonMapper.valueToTree(unpublished);
        JsonNode noMinutesJson = jsonMapper.valueToTree(noMinutes);

        // then
        assertThat(publishedJson.get("minutesPublished").isBoolean()).isTrue();
        assertThat(publishedJson.get("minutesPublished").asBoolean()).isTrue();
        assertThat(unpublishedJson.get("minutesPublished").isBoolean()).isTrue();
        assertThat(unpublishedJson.get("minutesPublished").asBoolean()).isFalse();
        assertThat(noMinutesJson.get("minuteStatus").isNull()).isTrue();
        assertThat(noMinutesJson.get("minutesPublished").asBoolean()).isFalse();
    }

    private Meeting meeting(Long id) {
        Meeting meeting = Meeting.builder().title("회의").maxParticipants(10)
                .startAt(LocalDateTime.of(2026, 12, 15, 14, 0)).endAt(LocalDateTime.of(2026, 12, 15, 15, 0))
                .build();
        ReflectionTestUtils.setField(meeting, "id", id);
        ReflectionTestUtils.setField(meeting, "status", MeetingStatus.ENDED);
        return meeting;
    }
}
