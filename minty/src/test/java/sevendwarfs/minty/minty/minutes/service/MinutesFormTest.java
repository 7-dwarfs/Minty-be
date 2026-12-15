//package sevendwarfs.minty.minty.minutes.service;
//
//import java.util.ArrayList;
//import java.util.List;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import tools.jackson.databind.JsonNode;
//import tools.jackson.databind.json.JsonMapper;
//
//import static org.assertj.core.api.Assertions.assertThat;
//
//class MinutesFormTest {
//
//    private final JsonMapper jsonMapper = JsonMapper.shared();
//
//    @Test
//    @DisplayName("회의록 항목 스키마는 모든 object의 필드를 required로 두고 추가 속성을 막는다")
//    void jsonSchema_strictObjects() throws Exception {
//        // given
//        JsonNode schema = jsonMapper.readTree(MinutesForm.JSON_SCHEMA);
//
//        // when & then
//        assertStrictObject(schema);
//        assertThat(schema.path("properties").propertyNames())
//                .containsExactly("summary", "purposes", "discussions", "decisions", "openIssues",
//                        "actionItems", "nextMeetings");
//
//        JsonNode actionItem = schema.path("properties").path("actionItems").path("items");
//        assertStrictObject(actionItem);
//        assertThat(names(actionItem.path("required")))
//                .containsExactly("task", "assignee", "dueDate");
//        assertThat(typeNames(actionItem.path("properties").path("assignee").path("type")))
//                .containsExactly("string", "null");
//
//        JsonNode nextMeeting = schema.path("properties").path("nextMeetings").path("items");
//        assertStrictObject(nextMeeting);
//        assertThat(names(nextMeeting.path("required")))
//                .containsExactly("schedule", "agenda");
//        assertThat(typeNames(nextMeeting.path("properties").path("schedule").path("type")))
//                .containsExactly("string", "null");
//        assertThat(typeNames(nextMeeting.path("properties").path("agenda").path("type")))
//                .containsExactly("string", "null");
//    }
//
//    private void assertStrictObject(JsonNode node) {
//        assertThat(node.path("type").asString()).isEqualTo("object");
//        assertThat(node.path("additionalProperties").asBoolean()).isFalse();
//        assertThat(names(node.path("required")))
//                .containsExactlyInAnyOrderElementsOf(node.path("properties").propertyNames());
//    }
//
//    private List<String> names(JsonNode arrayNode) {
//        List<String> names = new ArrayList<>();
//        arrayNode.forEach(node -> names.add(node.asString()));
//        return names;
//    }
//
//    private List<String> typeNames(JsonNode typeNode) {
//        List<String> types = new ArrayList<>();
//        typeNode.forEach(node -> types.add(node.asString()));
//        return types;
//    }
//}
