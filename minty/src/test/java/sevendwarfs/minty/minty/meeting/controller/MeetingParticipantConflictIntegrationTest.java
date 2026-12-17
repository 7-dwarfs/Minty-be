package sevendwarfs.minty.minty.meeting.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.meeting.repository.MeetingParticipantRepository;
import sevendwarfs.minty.minty.meeting.repository.MeetingRepository;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

// 로그인 필터부터 DB까지 거쳐, 폼에서 쓰는 조회와 예약할 때의 검사가 같은 결과를 내는지 확인한다.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MeetingParticipantConflictIntegrationTest {

    private static final String CONFLICT_REASON = "다른 회의가 있는 참여자가 포함되어 있습니다.";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private MeetingParticipantRepository meetingParticipantRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    // 지난 시간은 예약할 수 없어서 현재 시각을 기준으로 잡는다
    private final LocalDateTime startAt = LocalDateTime.now().plusDays(7).truncatedTo(ChronoUnit.HOURS);

    private MockMvc mockMvc;
    private Member busyHost;
    private Member busyInvitee;
    private Member otherHost;
    private Member freeInvitee;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        busyHost = saveMember("바쁜 주최자");
        busyInvitee = saveMember("바쁜 참여자");
        otherHost = saveMember("다른 주최자");
        freeInvitee = saveMember("한가한 참여자");

        book(busyHost, startAt, busyInvitee).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("일정 중복을 조회하면 겹치는 참여자의 ID와 이름만 반환한다")
    void findsConflictingInvitee() throws Exception {
        findConflicts(otherHost, startAt.plusMinutes(30), busyInvitee, freeInvitee)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].length()").value(2))
            .andExpect(jsonPath("$.data[0].memberId").value(busyInvitee.getId()))
            .andExpect(jsonPath("$.data[0].name").value("바쁜 참여자"));
    }

    @Test
    @DisplayName("회원 ID 없이 조회하면 로그인 회원의 일정 중복을 반환한다")
    void findsConflictingHost() throws Exception {
        mockMvc.perform(get("/api/meetings/participant-conflicts")
                .header(HttpHeaders.AUTHORIZATION, bearerToken(busyHost))
                .param("startAt", startAt.toString())
                .param("endAt", startAt.plusHours(1).toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].memberId").value(busyHost.getId()));
    }

    @Test
    @DisplayName("참여자나 주최자의 일정이 겹치면 예약이 409로 막히고 아무것도 저장되지 않는다")
    void rejectsConflictingReservation() throws Exception {
        // given
        long meetingCount = meetingRepository.count();
        long participantCount = meetingParticipantRepository.count();

        // when & then
        book(otherHost, startAt.plusMinutes(30), busyInvitee, freeInvitee)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.data.reason").value(CONFLICT_REASON));
        book(busyHost, startAt.plusMinutes(30), freeInvitee)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.data.reason").value(CONFLICT_REASON));
        assertThat(meetingRepository.count()).isEqualTo(meetingCount);
        assertThat(meetingParticipantRepository.count()).isEqualTo(participantCount);
    }

    @Test
    @DisplayName("앞 회의가 끝나는 시각에 시작하면 겹치지 않아 예약할 수 있다")
    void createsMeetingRightAfterPrevious() throws Exception {
        findConflicts(otherHost, startAt.plusHours(1), busyInvitee)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isEmpty());
        book(otherHost, startAt.plusHours(1), busyInvitee).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("시작 시간을 보내지 않으면 400과 실패한 필드를 반환한다")
    void rejectsMissingStartAt() throws Exception {
        mockMvc.perform(get("/api/meetings/participant-conflicts")
                .header(HttpHeaders.AUTHORIZATION, bearerToken(otherHost))
                .param("endAt", startAt.toString()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.data.reason").value("시작 시간은 필수 입력입니다."))
            .andExpect(jsonPath("$.data.field").value("startAt"));
    }

    @Test
    @DisplayName("로그인하지 않고 조회하면 401을 반환한다")
    void rejectsWithoutLogin() throws Exception {
        mockMvc.perform(get("/api/meetings/participant-conflicts")).andExpect(status().isUnauthorized());
    }

    private ResultActions findConflicts(Member loginMember, LocalDateTime start, Member first, Member... others)
        throws Exception {
        return mockMvc.perform(get("/api/meetings/participant-conflicts")
            .header(HttpHeaders.AUTHORIZATION, bearerToken(loginMember))
            .param("startAt", start.toString())
            .param("endAt", start.plusHours(1).toString())
            .param("memberIds", joinIds(first, others)));
    }

    // 1시간짜리 외부 회의를 예약한다
    private ResultActions book(Member host, LocalDateTime start, Member first, Member... others) throws Exception {
        return mockMvc.perform(post("/api/meetings")
            .header(HttpHeaders.AUTHORIZATION, bearerToken(host))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "location": "강남역 카페",
                  "title": "주간 회의",
                  "startAt": "%s",
                  "endAt": "%s",
                  "maxParticipants": 4,
                  "participantIds": [%s]
                }
                """.formatted(start, start.plusHours(1), joinIds(first, others))));
    }

    private String joinIds(Member first, Member... others) {
        StringBuilder ids = new StringBuilder(String.valueOf(first.getId()));
        for (Member other : others) {
            ids.append(",").append(other.getId());
        }
        return ids.toString();
    }

    private Member saveMember(String name) {
        return memberRepository.save(Member.builder().provider(AuthProvider.KAKAO)
            .providerId("participant-conflict-" + name).name(name).build());
    }

    private String bearerToken(Member member) {
        return "Bearer " + jwtTokenProvider.createAccessToken(member.getId());
    }
}
