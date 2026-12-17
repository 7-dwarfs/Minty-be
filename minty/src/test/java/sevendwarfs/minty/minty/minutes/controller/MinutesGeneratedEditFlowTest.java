package sevendwarfs.minty.minty.minutes.controller;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
import sevendwarfs.minty.minty.minutes.integration.MinutesAiClient;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
import sevendwarfs.minty.minty.minutes.repository.MinutesRevisionRepository;
import sevendwarfs.minty.minty.minutes.service.MinutesService;
import sevendwarfs.minty.minty.minutes.service.MinutesTiptapConverter;
import sevendwarfs.minty.minty.recording.entity.Recording;
import sevendwarfs.minty.minty.recording.entity.TranscriptStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.recording;
import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.transcript;

/**
 * 생성 경로가 만든 회의록을 조회하고 수정하는 흐름을 AI 호출 없이 끝까지 확인한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class MinutesGeneratedEditFlowTest {

    private static final String ITEMS_JSON = """
            {
              "summary": "회의에서 다음 일정을 정했습니다.",
              "purposes": ["다음 분기 일정 논의"],
              "discussions": ["배포 일정 조정"],
              "decisions": ["다음 주 수요일에 배포"],
              "openIssues": ["테스트 범위 확정"],
              "actionItems": [
                {"task": "배포 체크리스트 작성", "assignee": "김민수", "dueDate": "다음 주 화요일"}
              ],
              "nextMeetings": [
                {"schedule": "다음 주 금요일 오후 3시", "agenda": "배포 결과 점검"}
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtTokenProvider tokenProvider;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private MinutesService minutesService;
    @Autowired
    private MinutesTiptapConverter converter;
    @Autowired
    private MinutesRepository minutesRepository;
    @Autowired
    private MinutesRevisionRepository revisions;
    @Autowired
    private JsonMapper mapper;
    @MockitoBean
    private MinutesAiClient aiClient;

    private TransactionTemplate transaction;
    private Member host;
    private Member guest;
    private Member outsider;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            String code = UUID.randomUUID().toString();
            host = persistMember(code + "-h");
            guest = persistMember(code + "-g");
            outsider = persistMember(code + "-o");
        });
        given(aiClient.generateMinutes(anyString())).willReturn(mapper.readTree(ITEMS_JSON));
        given(aiClient.generateOneLineSummary(anyString())).willReturn("배포 일정을 정했습니다.");
    }

    @Test
    @DisplayName("생성 경로가 만든 회의록을 조회하면 완료 상태와 변환된 본문이 보이고 첫 수정에서 AI 원본이 첫 기록으로 남고 편집을 마치면 수정이 다음 기록이 된다")
    void generated_thenViewThenEdit() throws Exception {
        // given
        Long meetingId = createMeeting(true);
        minutesService.generate(meetingId);
        JsonNode generated = converter.convertToTiptap(mapper.readTree(ITEMS_JSON));

        // when & then
        JsonNode viewed = body(view(meetingId, guest).andExpect(status().isOk()));
        assertThat(viewed.at("/data/minutes/status").asString()).isEqualTo("COMPLETED");
        assertThat(viewed.at("/data/minutes/version").asInt()).isZero();
        assertThat(viewed.at("/data/viewer/canEdit").asBoolean()).isTrue();
        assertThat(viewed.at("/data/minutes/content")).isEqualTo(generated);
        assertThat(viewed.at("/data/minutes/content/type").asString()).isEqualTo("doc");
        assertThat(viewed.at("/data/minutes/content/content/11/type").asString()).isEqualTo("table");
        long guestParticipantId = viewed.at("/data/viewer/participantId").asLong();
        assertThat(mapper.readTree(stored(meetingId).getContent())).isEqualTo(generated);
        assertThat(revisions.findLatestRevisionNo(stored(meetingId).getId())).isZero();

        JsonNode edited = withExtraParagraph(generated, "참석자가 덧붙인 문장");
        save(meetingId, guest, 0, edited).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.revisionNo").value(1));
        assertThat(mapper.readTree(stored(meetingId).getContent())).isEqualTo(edited);
        assertThat(stored(meetingId).getLastEditor().getMember().getId()).isEqualTo(guest.getId());
        assertThat(revisions.findLatestRevisionNo(stored(meetingId).getId())).isEqualTo(1);
        JsonNode first = body(revision(meetingId, guest, 1).andExpect(status().isOk()));
        assertThat(first.at("/data/changeType").asString()).isEqualTo("AI_GENERATED");
        assertThat(first.at("/data/editor").isNull()).isTrue();
        assertThat(first.at("/data/content")).isEqualTo(generated);

        mockMvc.perform(authorized(post("/api/meetings/" + meetingId + "/minutes/revisions"), guest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.historySaved").value(true))
                .andExpect(jsonPath("$.data.revisionNo").value(2));
        JsonNode second = body(revision(meetingId, guest, 2).andExpect(status().isOk()));
        assertThat(second.at("/data/changeType").asString()).isEqualTo("EDIT");
        assertThat(second.at("/data/editor/participantId").asLong()).isEqualTo(guestParticipantId);
        assertThat(second.at("/data/content")).isEqualTo(edited);
    }

    @Test
    @DisplayName("같은 요청을 다시 보내면 변화 없이 200이고 오래된 버전으로 다른 내용을 보내면 409이며 내용은 그대로다")
    void staleVersion_conflict() throws Exception {
        // given
        Long meetingId = createMeeting(true);
        minutesService.generate(meetingId);
        JsonNode generated = converter.convertToTiptap(mapper.readTree(ITEMS_JSON));
        JsonNode first = withExtraParagraph(generated, "첫 수정");
        save(meetingId, guest, 0, first).andExpect(status().isOk());

        // when & then
        save(meetingId, guest, 0, first).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));
        save(meetingId, host, 0, withExtraParagraph(generated, "겹친 수정")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.code").value("MINUTES_EDIT_CONFLICT"));
        assertThat(mapper.readTree(stored(meetingId).getContent())).isEqualTo(first);
        assertThat(stored(meetingId).getVersion()).isEqualTo(1);
        assertThat(revisions.findLatestRevisionNo(stored(meetingId).getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("참여자가 아니면 조회와 수정이 모두 403이고 내용은 그대로다")
    void nonParticipant_forbidden() throws Exception {
        // given
        Long meetingId = createMeeting(true);
        minutesService.generate(meetingId);
        JsonNode generated = converter.convertToTiptap(mapper.readTree(ITEMS_JSON));

        // when & then
        view(meetingId, outsider).andExpect(status().isForbidden());
        save(meetingId, outsider, 0, withExtraParagraph(generated, "침입")).andExpect(status().isForbidden());
        assertThat(mapper.readTree(stored(meetingId).getContent())).isEqualTo(generated);
        assertThat(stored(meetingId).getVersion()).isZero();
    }

    @Test
    @DisplayName("생성이 진행 중이거나 실패했으면 수정은 409이고 조회는 상태만 돌려준다")
    void processingAndFailed_blocked() throws Exception {
        // given
        Long processing = createMeeting(true);
        transaction.executeWithoutResult(status -> {
            Minutes minutes = Minutes.builder().meeting(entityManager.getReference(Meeting.class, processing)).build();
            minutes.startProcessing();
            entityManager.persist(minutes);
        });
        Long failed = createMeeting(true);
        given(aiClient.generateMinutes(anyString())).willThrow(new IllegalStateException("AI 실패"));
        minutesService.generate(failed);
        JsonNode document = converter.convertToTiptap(mapper.readTree(ITEMS_JSON));

        // when & then
        assertThat(stored(failed).getStatus()).isEqualTo(MinutesStatus.FAILED);
        save(processing, guest, 0, document).andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.code").value("MINUTES_NOT_READY"));
        save(failed, guest, 0, document).andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.code").value("MINUTES_NOT_READY"));
        view(processing, guest).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.minutes.status").value("PROCESSING"));
        view(failed, guest).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.minutes.status").value("FAILED"));
    }

    @Test
    @DisplayName("실패한 회의록을 다시 시도해 완료되면 같은 방식으로 수정할 수 있다")
    void retryAfterFailure_thenEdit() throws Exception {
        // given
        Long meetingId = createMeeting(true);
        given(aiClient.generateMinutes(anyString())).willThrow(new IllegalStateException("AI 실패"));
        minutesService.generate(meetingId);
        willReturn(mapper.readTree(ITEMS_JSON)).given(aiClient).generateMinutes(anyString());
        JsonNode generated = converter.convertToTiptap(mapper.readTree(ITEMS_JSON));

        // when
        minutesService.generate(meetingId);

        // then
        assertThat(stored(meetingId).getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        save(meetingId, guest, 0, withExtraParagraph(generated, "재시도 뒤 수정")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    @DisplayName("수정 기록이 있는 완료 회의록에 재시도를 보내도 내용과 버전과 기록은 바뀌지 않는다")
    void retryOnEditedMinutes_keepsInvariants() throws Exception {
        // given
        Long meetingId = createMeeting(true);
        minutesService.generate(meetingId);
        JsonNode generated = converter.convertToTiptap(mapper.readTree(ITEMS_JSON));
        JsonNode edited = withExtraParagraph(generated, "수정");
        save(meetingId, guest, 0, edited).andExpect(status().isOk());

        // when & then
        assertThatThrownBy(() -> minutesService.generate(meetingId)).isInstanceOf(IllegalStateException.class);
        assertThat(mapper.readTree(stored(meetingId).getContent())).isEqualTo(edited);
        assertThat(stored(meetingId).getStatus()).isEqualTo(MinutesStatus.COMPLETED);
        assertThat(stored(meetingId).getVersion()).isEqualTo(1);
        assertThat(revisions.findLatestRevisionNo(stored(meetingId).getId())).isEqualTo(1);
    }

    private ResultActions view(Long meetingId, Member caller) throws Exception {
        return mockMvc.perform(authorized(get("/api/meetings/" + meetingId + "/minutes"), caller));
    }

    private ResultActions revision(Long meetingId, Member caller, int revisionNo) throws Exception {
        return mockMvc.perform(authorized(get("/api/meetings/" + meetingId + "/minutes/revisions/" + revisionNo),
                caller));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return mapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private ResultActions save(Long meetingId, Member caller, int baseVersion, JsonNode content) throws Exception {
        ObjectNode body = mapper.createObjectNode().put("baseVersion", baseVersion);
        body.set("content", content);
        return mockMvc.perform(authorized(patch("/api/meetings/" + meetingId + "/minutes"), caller)
                .content(mapper.writeValueAsString(body)));
    }

    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder builder, Member caller) {
        return builder.header(HttpHeaders.AUTHORIZATION,
                JwtTokenProvider.BEARER_PREFIX + tokenProvider.createAccessToken(caller.getId()))
                .contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode withExtraParagraph(JsonNode document, String text) {
        ObjectNode copy = (ObjectNode) document.deepCopy();
        ObjectNode paragraph = ((ArrayNode) copy.get("content")).addObject();
        paragraph.put("type", "paragraph");
        paragraph.putArray("content").addObject().put("type", "text").put("text", text);
        return copy;
    }

    private Long createMeeting(boolean withTranscript) {
        return transaction.execute(status -> {
            var meeting = meeting(host, UUID.randomUUID().toString().substring(0, 12));
            entityManager.persist(meeting);
            entityManager.persist(participant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED));
            entityManager.persist(participant(meeting, guest, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED));
            if (withTranscript) {
                Recording recording = recording(meeting, "recordings/" + UUID.randomUUID() + ".webm");
                entityManager.persist(recording);
                entityManager.persist(transcript(recording, TranscriptStatus.DONE, "회의 전사 내용"));
            }
            entityManager.flush();
            return meeting.getId();
        });
    }

    private Member persistMember(String providerId) {
        Member member = member(providerId, "회원", null, MemberStatus.ACTIVE);
        entityManager.persist(member);
        return member;
    }

    private Minutes stored(Long meetingId) {
        return transaction.execute(status -> {
            Minutes minutes = minutesRepository.findByMeetingId(meetingId).orElseThrow();
            minutes.getLastEditor();
            if (minutes.getLastEditor() != null) {
                minutes.getLastEditor().getMember().getId();
            }
            return minutes;
        });
    }
}
