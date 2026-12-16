package sevendwarfs.minty.minty.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Department;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.repository.DepartmentRepository;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.member.repository.OrganizationRepository;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProfileCreateIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MemberRepository members;

    @Autowired
    private OrganizationRepository organizations;

    @Autowired
    private DepartmentRepository departments;

    @Autowired
    private JwtTokenProvider tokens;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @DisplayName("인증된 회원의 프로필 생성은 201을 반환하고 DB 상태를 완료로 바꾼다")
    void createsProfile() throws Exception {
        // given
        Member member = saveMember();
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Department department = departments.save(Department.builder()
                .organization(organization).name("개발팀").build());

        // when & then
        mvc.perform(post("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"01012345678\",\"organizationId\":" + organization.getId()
                                + ",\"department\":" + department.getId() + ",\"position\":\"개발자\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.profileCompleted").value(true))
                .andExpect(jsonPath("$.data.department").value(department.getId()))
                .andExpect(jsonPath("$.data.position").value("개발자"));

        assertThat(members.findById(member.getId()).orElseThrow().isProfileCompleted()).isTrue();
    }

    @Test
    @DisplayName("이름과 이메일이 없는 회원도 201로 저장하고 프로필을 완료한다")
    void createsProfileWithoutNameAndEmail() throws Exception {
        Member member = members.save(Member.builder().provider(AuthProvider.GITHUB)
                .providerId("incomplete-" + System.nanoTime()).build());
        Organization organization = organizations.save(Organization.builder().name("민티").build());

        mvc.perform(post("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"01012345678\",\"organizationId\":" + organization.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.profileCompleted").value(true));

        assertThat(member.getPhone()).isEqualTo("01012345678");
        assertThat(member.getName()).isNull();
        assertThat(member.getEmail()).isNull();
        assertThat(member.isProfileCompleted()).isTrue();
    }

    @Test
    @DisplayName("전화번호 형식이 잘못되면 400이고 회원 정보는 유지된다")
    void rejectsInvalidPhone() throws Exception {
        // given
        Member member = saveMember();
        Organization organization = organizations.save(Organization.builder().name("민티").build());

        // when & then
        mvc.perform(post("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"010-1234-5678\",\"organizationId\":" + organization.getId() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));

        assertThat(member.getPhone()).isNull();
        assertThat(member.isProfileCompleted()).isFalse();
    }

    @Test
    @DisplayName("필수 전화번호가 누락되면 400이다")
    void rejectsMissingPhone() throws Exception {
        Member member = saveMember();
        mvc.perform(post("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
        assertThat(member.isProfileCompleted()).isFalse();
    }

    @Test
    @DisplayName("없는 소속은 404이고 회원 정보는 유지된다")
    void rejectsUnknownOrganization() throws Exception {
        // given
        Member member = saveMember();

        // when & then
        mvc.perform(post("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"01012345678\",\"organizationId\":999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.data.code").value("ORGANIZATION_NOT_FOUND"));

        assertThat(member.getPhone()).isNull();
        assertThat(member.isProfileCompleted()).isFalse();
    }

    @Test
    @DisplayName("인증되지 않은 프로필 생성 요청은 401이다")
    void rejectsUnauthenticatedRequest() throws Exception {
        mvc.perform(post("/api/users/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private Member saveMember() {
        return members.save(Member.builder().provider(AuthProvider.GITHUB)
                .providerId("profile-" + System.nanoTime())
                .name("민트").email("mint@example.com").build());
    }
}
