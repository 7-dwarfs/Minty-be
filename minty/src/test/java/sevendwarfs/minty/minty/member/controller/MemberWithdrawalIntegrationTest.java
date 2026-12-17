package sevendwarfs.minty.minty.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Department;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.repository.DepartmentRepository;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import sevendwarfs.minty.minty.member.repository.OrganizationRepository;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberWithdrawalIntegrationTest {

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
    @DisplayName("재인증 없이 기존 탈퇴 API를 호출하면 회원 상태를 유지한다")
    void rejectsWithdrawalWithoutReauthentication() throws Exception {
        Organization organization = organizations.save(Organization.builder().name("민티").build());
        Department department = departments.save(Department.builder()
                .organization(organization).name("개발팀").build());
        Member member = members.save(Member.builder()
                .provider(AuthProvider.GITHUB)
                .providerId("withdrawal-" + System.nanoTime())
                .name("민트")
                .email("mint@example.com")
                .profileImageUrl("https://example.com/avatar.png")
                .build());
        member.updateProfile("민트", "mint@example.com", "01012345678", organization, department,
                "개발자", "민트별명");
        String token = tokens.createAccessToken(member.getId());

        mvc.perform(delete("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        Member unchanged = members.findById(member.getId()).orElseThrow();
        assertThat(unchanged.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(unchanged.getWithdrawnAt()).isNull();

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("인증되지 않은 회원 탈퇴 요청은 401을 반환한다")
    void rejectsUnauthenticatedWithdrawal() throws Exception {
        mvc.perform(delete("/api/users/me")).andExpect(status().isUnauthorized());
    }
}
