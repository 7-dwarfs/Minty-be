package sevendwarfs.minty.minty.meeting.controller;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MeetingCalendarIntegrationTest {

    private static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 15, 14, 0);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JwtTokenProvider tokens;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @ParameterizedTest
    @EnumSource(value = InviteStatus.class, names = {"PENDING", "ACCEPTED"})
    @DisplayName("같은 회의라도 로그인한 참여자의 초대 상태를 반환한다")
    void returnsAuthenticatedMembersInviteStatus(InviteStatus inviteStatus) throws Exception {
        Member host = saveMember("host");
        Member attendee = saveMember("attendee");
        Meeting meeting = saveMeeting(host, "초대 상태 확인", START_AT);
        saveParticipant(meeting, host, ParticipantRole.HOST, InviteStatus.ACCEPTED);
        saveParticipant(meeting, attendee, ParticipantRole.ATTENDEE, inviteStatus);

        mvc.perform(calendarRequest(attendee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].meetingId").value(meeting.getId()))
                .andExpect(jsonPath("$.data[0].role").value("ATTENDEE"))
                .andExpect(jsonPath("$.data[0].inviteStatus").value(inviteStatus.name()))
                .andExpect(jsonPath("$.data[0].status").value("SCHEDULED"));

        mvc.perform(calendarRequest(host))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].role").value("HOST"))
                .andExpect(jsonPath("$.data[0].inviteStatus").value("ACCEPTED"));
    }

    @Test
    @DisplayName("거절·초대 취소·회의 취소·기간 밖·미초대 회의는 제외하고 겹친 회의를 시작순으로 반환한다")
    void preservesCalendarFiltersAndOrder() throws Exception {
        Member host = saveMember("host");
        Member attendee = saveMember("attendee");
        Meeting accepted = saveMeeting(host, "수락한 회의", START_AT);
        saveParticipant(accepted, attendee, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED);
        Meeting pending = saveMeeting(host, "기간 시작에 걸친 회의", LocalDateTime.of(2026, 11, 30, 23, 30));
        saveParticipant(pending, attendee, ParticipantRole.ATTENDEE, InviteStatus.PENDING);

        for (InviteStatus excluded : new InviteStatus[] {InviteStatus.DECLINED, InviteStatus.CANCELED}) {
            Meeting meeting = saveMeeting(host, excluded.name(), START_AT);
            saveParticipant(meeting, attendee, ParticipantRole.ATTENDEE, excluded);
        }
        Meeting canceled = saveMeeting(host, "취소한 회의", START_AT);
        saveParticipant(canceled, attendee, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED);
        canceled.cancel();
        Meeting outside = saveMeeting(host, "기간 밖 회의", LocalDateTime.of(2027, 1, 1, 0, 0));
        saveParticipant(outside, attendee, ParticipantRole.ATTENDEE, InviteStatus.ACCEPTED);
        Meeting unrelated = saveMeeting(host, "초대받지 않은 회의", START_AT);
        saveParticipant(unrelated, host, ParticipantRole.HOST, InviteStatus.ACCEPTED);

        mvc.perform(calendarRequest(attendee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].meetingId").value(pending.getId()))
                .andExpect(jsonPath("$.data[0].inviteStatus").value("PENDING"))
                .andExpect(jsonPath("$.data[1].meetingId").value(accepted.getId()))
                .andExpect(jsonPath("$.data[1].inviteStatus").value("ACCEPTED"));
    }

    private MockHttpServletRequestBuilder calendarRequest(Member member) {
        return get("/api/meetings/calendar")
                .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                .param("from", "2026-12-01")
                .param("to", "2026-12-31");
    }

    private Member saveMember(String providerId) {
        Member member = Member.builder()
                .provider(AuthProvider.GITHUB).providerId(providerId).name(providerId).build();
        entityManager.persist(member);
        return member;
    }

    private Meeting saveMeeting(Member host, String title, LocalDateTime startAt) {
        Meeting meeting = Meeting.builder()
                .host(host).title(title).location("외부 회의 장소").maxParticipants(3)
                .startAt(startAt).endAt(startAt.plusHours(1)).build();
        entityManager.persist(meeting);
        return meeting;
    }

    private void saveParticipant(Meeting meeting, Member member, ParticipantRole role, InviteStatus inviteStatus) {
        entityManager.persist(MeetingParticipant.builder()
                .meeting(meeting).member(member).role(role).inviteStatus(inviteStatus).build());
    }
}
