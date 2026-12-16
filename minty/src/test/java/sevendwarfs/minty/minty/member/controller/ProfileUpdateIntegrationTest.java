package sevendwarfs.minty.minty.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class ProfileUpdateIntegrationTest {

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
    @DisplayName("인증된 회원은 프로필 항목을 수정하고 생략된 항목과 소속은 유지한다")
    void updatesProfileAndPreservesOmittedValues() throws Exception {
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Department oldDepartment = departments.save(Department.builder()
                .organization(organization).name("기획팀").build());
        Department newDepartment = departments.save(Department.builder()
                .organization(organization).name("개발팀").build());
        Member member = saveMember(organization, oldDepartment);

        mvc.perform(put("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"새 이름\",\"email\":\"new@example.com\",\"department\":"
                                + newDepartment.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("새 이름"))
                .andExpect(jsonPath("$.data.email").value("new@example.com"))
                .andExpect(jsonPath("$.data.phone").value("01012345678"))
                .andExpect(jsonPath("$.data.nickname").value("민트별명"))
                .andExpect(jsonPath("$.data.profileImageUrl").value("https://example.com/avatar.png"))
                .andExpect(jsonPath("$.data.organizationId").value(organization.getId()))
                .andExpect(jsonPath("$.data.organizationName").value("민티"))
                .andExpect(jsonPath("$.data.departmentId").value(newDepartment.getId()))
                .andExpect(jsonPath("$.data.departmentName").value("개발팀"))
                .andExpect(jsonPath("$.data.position").value("개발자"));

        Member updated = members.findById(member.getId()).orElseThrow();
        assertThat(updated.getOrganization().getId()).isEqualTo(organization.getId());
        assertThat(updated.getDepartment().getId()).isEqualTo(newDepartment.getId());
        assertThat(updated.getPhone()).isEqualTo("01012345678");
        assertThat(oldDepartment.getId()).isNotEqualTo(updated.getDepartment().getId());
    }

    @Test
    @DisplayName("요청에 null을 지정한 선택 프로필 항목을 비운다")
    void clearsExplicitlyNullProfileValues() throws Exception {
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Department department = departments.save(Department.builder().organization(organization).name("개발팀").build());
        Member member = saveMember(organization, department);

        mvc.perform(put("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":null,\"department\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").doesNotExist())
                .andExpect(jsonPath("$.data.departmentId").doesNotExist())
                .andExpect(jsonPath("$.data.departmentName").doesNotExist());

        Member updated = members.findById(member.getId()).orElseThrow();
        assertThat(updated.getNickname()).isNull();
        assertThat(updated.getDepartment()).isNull();
        assertThat(updated.getOrganization().getId()).isEqualTo(organization.getId());
    }

    @Test
    @DisplayName("잘못된 요청 데이터는 400을 반환하고 프로필을 바꾸지 않는다")
    void rejectsInvalidInput() throws Exception {
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Member member = saveMember(organization, null);

        mvc.perform(put("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"010-1234-5678\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));

        assertThat(member.getPhone()).isEqualTo("01012345678");
    }

    @Test
    @DisplayName("다른 소속의 부서를 지정하면 400을 반환한다")
    void rejectsDepartmentFromAnotherOrganization() throws Exception {
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Organization anotherOrganization = organizations.save(Organization.builder().name("다른 소속").build());
        Department department = departments.save(Department.builder()
                .organization(anotherOrganization).name("개발팀").build());
        Member member = saveMember(organization, null);

        mvc.perform(put("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"department\":" + department.getId() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_DEPARTMENT"));
    }

    @Test
    @DisplayName("없는 부서를 지정하면 404를 반환한다")
    void rejectsUnknownDepartment() throws Exception {
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Member member = saveMember(organization, null);

        mvc.perform(put("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"department\":999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.data.code").value("DEPARTMENT_NOT_FOUND"));
    }

    @Test
    @DisplayName("인증되지 않은 프로필 수정 요청은 401을 반환한다")
    void rejectsUnauthenticatedRequest() throws Exception {
        mvc.perform(put("/api/users/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"새 이름\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("인증된 회원은 프로필 상세 정보와 소속·부서 이름을 조회한다")
    void findsProfileDetails() throws Exception {
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Department department = departments.save(Department.builder().organization(organization).name("개발팀").build());
        Member member = saveMember(organization, department);

        mvc.perform(get("/api/users/me/profile")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(member.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(member.getId()))
                .andExpect(jsonPath("$.data.name").value("민트"))
                .andExpect(jsonPath("$.data.email").value("mint@example.com"))
                .andExpect(jsonPath("$.data.phone").value("01012345678"))
                .andExpect(jsonPath("$.data.nickname").value("민트별명"))
                .andExpect(jsonPath("$.data.profileImageUrl").value("https://example.com/avatar.png"))
                .andExpect(jsonPath("$.data.organizationId").value(organization.getId()))
                .andExpect(jsonPath("$.data.organizationName").value("민티"))
                .andExpect(jsonPath("$.data.departmentId").value(department.getId()))
                .andExpect(jsonPath("$.data.departmentName").value("개발팀"))
                .andExpect(jsonPath("$.data.position").value("개발자"));
    }

    @Test
    @DisplayName("인증되지 않은 프로필 상세 조회 요청은 401을 반환한다")
    void rejectsUnauthenticatedProfileDetailRequest() throws Exception {
        mvc.perform(get("/api/users/me/profile"))
                .andExpect(status().isUnauthorized());
    }

    private Member saveMember(Organization organization, Department department) {
        Member member = Member.builder().provider(AuthProvider.GITHUB)
                .providerId("profile-update-" + System.nanoTime())
                .name("민트").email("mint@example.com")
                .profileImageUrl("https://example.com/avatar.png").build();
        member.updateProfile("민트", "mint@example.com", "01012345678", organization,
                department, "개발자", "민트별명");
        return members.save(member);
    }
}
