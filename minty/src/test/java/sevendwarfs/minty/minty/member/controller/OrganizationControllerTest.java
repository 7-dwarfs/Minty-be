//package sevendwarfs.minty.minty.member.controller;
//
//import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
//import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
//
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.web.servlet.MockMvc;
//import org.springframework.test.web.servlet.setup.MockMvcBuilders;
//import org.springframework.transaction.annotation.Transactional;
//import org.springframework.web.context.WebApplicationContext;
//import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
//import sevendwarfs.minty.minty.member.entity.Department;
//import sevendwarfs.minty.minty.member.entity.Organization;
//import sevendwarfs.minty.minty.member.repository.DepartmentRepository;
//import sevendwarfs.minty.minty.member.repository.OrganizationRepository;
//
//@SpringBootTest
//@ActiveProfiles("test")
//@Transactional
//class OrganizationControllerTest {
//
//    @Autowired
//    private WebApplicationContext context;
//
//    @Autowired
//    private OrganizationRepository organizations;
//
//    @Autowired
//    private DepartmentRepository departments;
//
//    @Autowired
//    private JwtTokenProvider tokens;
//
//    private MockMvc mvc;
//
//    @BeforeEach
//    void setUp() {
//        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
//    }
//
//    @Test
//    @DisplayName("소속명 검색은 일치하는 소속의 ID와 이름을 data 배열로 반환한다")
//    void searchesOrganizations() throws Exception {
//        organizations.save(Organization.builder().name("민티 연구소").build());
//        organizations.save(Organization.builder().name("다른 회사").build());
//
//        mvc.perform(get("/api/organizations").param("keyword", "민티")
//                        .header("Authorization", bearerToken()))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.message").isString())
//                .andExpect(jsonPath("$.data[0].id").isNumber())
//                .andExpect(jsonPath("$.data[0].name").value("민티 연구소"))
//                .andExpect(jsonPath("$.data.length()").value(1));
//
//        mvc.perform(get("/api/organizations").param("keyword", "없는 소속")
//                        .header("Authorization", bearerToken()))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.data.length()").value(0));
//    }
//
//    @Test
//    @DisplayName("부서는 선택한 소속에서 표시 순서대로 조회하고 선택적 검색어를 적용한다")
//    void searchesDepartments() throws Exception {
//        Organization selected = organizations.save(Organization.builder().name("민티").build());
//        Organization other = organizations.save(Organization.builder().name("다른 회사").build());
//        departments.save(Department.builder().organization(selected).name("개발팀").sortOrder(2).build());
//        departments.save(Department.builder().organization(selected).name("기획팀").sortOrder(1).build());
//        departments.save(Department.builder().organization(other).name("영업팀").build());
//
//        mvc.perform(get("/api/organizations/{organizationId}/departments", selected.getId())
//                        .header("Authorization", bearerToken()))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.status").value(200))
//                .andExpect(jsonPath("$.data[0].name").value("기획팀"))
//                .andExpect(jsonPath("$.data[1].name").value("개발팀"))
//                .andExpect(jsonPath("$.data.length()").value(2));
//
//        mvc.perform(get("/api/organizations/{organizationId}/departments", selected.getId())
//                        .param("keyword", "개발").header("Authorization", bearerToken()))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.data[0].name").value("개발팀"))
//                .andExpect(jsonPath("$.data.length()").value(1));
//    }
//
//    @Test
//    @DisplayName("없는 소속은 404이고 존재하는 소속의 부서 검색 결과가 없으면 빈 배열이다")
//    void distinguishesMissingOrganizationFromEmptyDepartments() throws Exception {
//        Organization organization = organizations.save(Organization.builder().name("민티").build());
//
//        mvc.perform(get("/api/organizations/{organizationId}/departments", organization.getId())
//                        .header("Authorization", bearerToken()))
//                .andExpect(status().isOk())
//                .andExpect(jsonPath("$.data.length()").value(0));
//
//        mvc.perform(get("/api/organizations/{organizationId}/departments", 999999L)
//                        .header("Authorization", bearerToken()))
//                .andExpect(status().isNotFound())
//                .andExpect(jsonPath("$.data.code").value("ORGANIZATION_NOT_FOUND"));
//    }
//
//    private String bearerToken() {
//        return "Bearer " + tokens.createAccessToken(1L);
//    }
//}
