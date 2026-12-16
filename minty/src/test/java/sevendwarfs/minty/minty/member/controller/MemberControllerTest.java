package sevendwarfs.minty.minty.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import sevendwarfs.minty.minty.member.dto.InviteeResponse;
import sevendwarfs.minty.minty.member.service.MemberService;

@ExtendWith(MockitoExtension.class)
class MemberControllerTest {

    @Mock
    private MemberService memberService;

    @InjectMocks
    private MemberController memberController;

    @Test
    @DisplayName("초대 대상 조회 결과를 200 응답으로 반환한다")
    void findsInvitees() {
        // given
        InviteeResponse invitee = new InviteeResponse(
            8L, "민트팀원", "mint@example.com", "개발팀", "매니저", "https://example.com/profile.png"
        );
        when(memberService.findInvitees(7L, "민트")).thenReturn(List.of(invitee));

        // when
        var response = memberController.findInvitees(7L, "민트");

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).containsExactly(invitee);
    }
}
