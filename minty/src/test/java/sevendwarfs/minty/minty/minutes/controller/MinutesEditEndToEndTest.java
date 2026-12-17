//package sevendwarfs.minty.minty.minutes.controller;
//
//import jakarta.persistence.EntityManager;
//import java.time.LocalDateTime;
//import java.util.UUID;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.MediaType;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.web.servlet.MockMvc;
//import org.springframework.test.web.servlet.ResultActions;
//import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
//import org.springframework.transaction.PlatformTransactionManager;
//import org.springframework.transaction.support.TransactionTemplate;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
//import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
//import sevendwarfs.minty.minty.member.entity.Member;
//import sevendwarfs.minty.minty.member.entity.MemberStatus;
//import sevendwarfs.minty.minty.minutes.entity.Minutes;
//import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;
//import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.meeting;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.member;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutes;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.minutesDocument;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.participant;
//import static sevendwarfs.minty.minty.minutes.support.MeetingMinutesFixtures.with;
//
///**
// * 서비스와 저장소를 목으로 바꾸지 않고 토큰부터 실제 쿼리까지 지난다.
// */
//@SpringBootTest
//@ActiveProfiles("test")
//@AutoConfigureMockMvc
//class MinutesEditEndToEndTest {
//
//    private static final String PRESENCE_BODY = "{\"sessionId\":\"tab\",\"version\":0,\"blockIndex\":1}";
//
//    @Autowired
//    private MockMvc mockMvc;
//    @Autowired
//    private JwtTokenProvider tokenProvider;
//    @Autowired
//    private EntityManager entityManager;
//    @Autowired
//    private PlatformTransactionManager transactionManager;
//    @Autowired
//    private MinutesRepository minutesRepository;
//
//    private TransactionTemplate transaction;
//    private Members members;
//
//    @BeforeEach
//    void setUp() {
//        transaction = new TransactionTemplate(transactionManager);
//        members = transaction.execute(status -> {
//            String code = UUID.randomUUID().toString();
//            return new Members(persistMember(code + "-h", MemberStatus.ACTIVE),
//                    persistMember(code + "-g", MemberStatus.ACTIVE),
//                    persistMember(code + "-o", MemberStatus.ACTIVE),
//                    persistMember(code + "-w", MemberStatus.WITHDRAWN));
//        });
//    }
//
//    @Test
//    @DisplayName("참여자가 완성된 회의록의 편집 위치를 알리면 200이다")
//    void presence_ok() throws Exception {
//        // given
//        Long meetingId = createMeeting(MinutesStatus.COMPLETED, null);
//
//        // when & then
//        presence(meetingId, members.guest()).andExpect(status().isOk())
//                .andExpect(jsonPath("$.data.length()").value(0));
//    }
//
//    @Test
//    @DisplayName("참여자가 아니거나 탈퇴한 회원이 편집 위치를 알리면 403이다")
//    void presence_forbidden() throws Exception {
//        // given
//        Long meetingId = createMeeting(MinutesStatus.COMPLETED, null);
//
//        // when & then
//        presence(meetingId, members.outsider()).andExpect(status().isForbidden());
//        presence(meetingId, members.withdrawn()).andExpect(status().isForbidden());
//    }
//
//    @Test
//    @DisplayName("없는 회의는 404이고 회의록이 없는 회의도 404다")
//    void presence_notFound() throws Exception {
//        // given
//        Long withoutMinutes = transaction.execute(status -> {
//            var meeting = meeting(members.host(), UUID.randomUUID().toString().substring(0, 12));
//            entityManager.persist(meeting);
//            entityManager.persist(participant(meeting, members.host(), ParticipantRole.HOST, InviteStatus.ACCEPTED));
//            return meeting.getId();
//        });
//
//        // when & then
//        presence(Long.MAX_VALUE, members.host()).andExpect(status().isNotFound());
//        presence(withoutMinutes, members.host()).andExpect(status().isNotFound());
//    }
//
//    @Test
//    @DisplayName("회의록이 만들어지는 중이거나 실패했거나 배포되었으면 편집 위치는 409다")
//    void presence_conflict() throws Exception {
//        // given
//        Long processing = createMeeting(MinutesStatus.PROCESSING, null);
//        Long failed = createMeeting(MinutesStatus.FAILED, null);
//        Long published = createMeeting(MinutesStatus.COMPLETED, LocalDateTime.of(2026, 12, 15, 16, 0));
//
//        // when & then
//        presence(processing, members.guest()).andExpect(status().isConflict())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_NOT_READY"));
//        presence(failed, members.guest()).andExpect(status().isConflict())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_NOT_READY"));
//        presence(published, members.guest()).andExpect(status().isConflict())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_PUBLISHED"));
//    }
//
//    @Test
//    @DisplayName("참여자가 저장하면 200이고 버전이 오르며 같은 버전으로 다른 내용을 또 저장하면 409다")
//    void save_ok_thenConflict() throws Exception {
//        // given
//        Long meetingId = createMeeting(MinutesStatus.COMPLETED, null);
//
//        // when & then
//        save(meetingId, members.guest(), 0, "첫 수정").andExpect(status().isOk())
//                .andExpect(jsonPath("$.data.version").value(1));
//        save(meetingId, members.host(), 0, "겹친 수정").andExpect(status().isConflict())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_EDIT_CONFLICT"));
//        assertThat(storedContent(meetingId)).contains("첫 수정").doesNotContain("겹친 수정");
//        assertThat(storedVersion(meetingId)).isEqualTo(1);
//    }
//
//    @Test
//    @DisplayName("참여자가 아니거나 탈퇴한 회원이 저장하면 403이고 내용은 그대로다")
//    void save_forbidden() throws Exception {
//        // given
//        Long meetingId = createMeeting(MinutesStatus.COMPLETED, null);
//
//        // when & then
//        save(meetingId, members.outsider(), 0, "침입").andExpect(status().isForbidden());
//        save(meetingId, members.withdrawn(), 0, "침입").andExpect(status().isForbidden());
//        assertThat(storedVersion(meetingId)).isZero();
//        assertThat(storedContent(meetingId)).doesNotContain("침입");
//    }
//
//    @Test
//    @DisplayName("회의록이 만들어지는 중이거나 실패했거나 배포되었으면 저장은 409이고 내용은 그대로다")
//    void save_blocked() throws Exception {
//        // given
//        Long processing = createMeeting(MinutesStatus.PROCESSING, null);
//        Long failed = createMeeting(MinutesStatus.FAILED, null);
//        Long published = createMeeting(MinutesStatus.COMPLETED, LocalDateTime.of(2026, 12, 15, 16, 0));
//
//        // when & then
//        save(processing, members.guest(), 0, "막힘").andExpect(status().isConflict())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_NOT_READY"));
//        save(failed, members.guest(), 0, "막힘").andExpect(status().isConflict())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_NOT_READY"));
//        save(published, members.guest(), 0, "막힘").andExpect(status().isConflict())
//                .andExpect(jsonPath("$.data.code").value("MINUTES_PUBLISHED"));
//        assertThat(storedContent(published)).doesNotContain("막힘");
//    }
//
//    private ResultActions presence(Long meetingId, Member caller) throws Exception {
//        return mockMvc.perform(authorized(post("/api/meetings/" + meetingId + "/minutes/presence"), caller)
//                .content(PRESENCE_BODY));
//    }
//
//    private ResultActions save(Long meetingId, Member caller, int baseVersion, String text) throws Exception {
//        String body = "{\"baseVersion\":" + baseVersion + ",\"content\":" + minutesDocument(text) + "}";
//        return mockMvc.perform(authorized(patch("/api/meetings/" + meetingId + "/minutes"), caller).content(body));
//    }
//
//    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder builder, Member caller) {
//        return builder.header(HttpHeaders.AUTHORIZATION,
//                JwtTokenProvider.BEARER_PREFIX + tokenProvider.createAccessToken(caller.getId()))
//                .contentType(MediaType.APPLICATION_JSON);
//    }
//
//    private Long createMeeting(MinutesStatus minutesStatus, LocalDateTime publishedAt) {
//        return transaction.execute(status -> {
//            var meeting = meeting(members.host(), UUID.randomUUID().toString().substring(0, 12));
//            entityManager.persist(meeting);
//            entityManager.persist(participant(meeting, members.host(), ParticipantRole.HOST, InviteStatus.ACCEPTED));
//            entityManager.persist(participant(meeting, members.guest(), ParticipantRole.ATTENDEE,
//                    InviteStatus.ACCEPTED));
//            entityManager.persist(participant(meeting, members.withdrawn(), ParticipantRole.ATTENDEE,
//                    InviteStatus.ACCEPTED));
//            Minutes minutes = minutes(meeting, minutesStatus,
//                    minutesStatus == MinutesStatus.COMPLETED ? minutesDocument("핵심 요약") : null, null);
//            with(minutes, "publishedAt", publishedAt);
//            entityManager.persist(minutes);
//            entityManager.flush();
//            return meeting.getId();
//        });
//    }
//
//    private Member persistMember(String providerId, MemberStatus memberStatus) {
//        Member member = member(providerId, "회원", null, memberStatus);
//        entityManager.persist(member);
//        return member;
//    }
//
//    private String storedContent(Long meetingId) {
//        return minutesRepository.findByMeetingId(meetingId).orElseThrow().getContent();
//    }
//
//    private int storedVersion(Long meetingId) {
//        return minutesRepository.findByMeetingId(meetingId).orElseThrow().getVersion();
//    }
//
//    private record Members(Member host, Member guest, Member outsider, Member withdrawn) {
//    }
//}
