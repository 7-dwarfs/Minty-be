package sevendwarfs.minty.minty.meeting.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import sevendwarfs.minty.minty.meeting.dto.MeetingRoomResponseDTO;
import sevendwarfs.minty.minty.meeting.entity.MeetingRoom;
import sevendwarfs.minty.minty.meeting.repository.MeetingRoomRepository;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.Organization;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class MeetingRoomServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long ORGANIZATION_ID = 10L;
    private static final LocalDateTime START_AT = LocalDateTime.of(2026, 12, 20, 14, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2026, 12, 20, 15, 0);

    @Mock
    private MeetingRoomRepository meetingRoomRepository;

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private MeetingRoomService meetingRoomService;

    private Member member;
    private MeetingRoom smallRoom;
    private MeetingRoom largeRoom;

    @BeforeEach
    void setUp() {
        Organization organization = Organization.builder().name("민티").build();
        ReflectionTestUtils.setField(organization, "id", ORGANIZATION_ID);

        member = Member.builder().provider(AuthProvider.KAKAO).providerId("member").name("회원").build();
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
        ReflectionTestUtils.setField(member, "organization", organization);

        smallRoom = MeetingRoom.builder().organization(organization).name("소회의실").capacity(6).build();
        ReflectionTestUtils.setField(smallRoom, "id", 1L);
        largeRoom = MeetingRoom.builder().organization(organization).name("대회의실").capacity(12).build();
        ReflectionTestUtils.setField(largeRoom, "id", 2L);
    }

    @Test
    @DisplayName("시간 없이 조회하면 소속 회의실 목록을 예약 가능 여부 없이 반환한다")
    void findMeetingRoomsWithoutTime() {
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(member));
        given(meetingRoomRepository.findByOrganizationIdOrderByNameAsc(ORGANIZATION_ID))
            .willReturn(List.of(largeRoom, smallRoom));

        List<MeetingRoomResponseDTO> response = meetingRoomService.findMeetingRooms(MEMBER_ID, null, null);

        assertThat(response).extracting(MeetingRoomResponseDTO::getName).containsExactly("대회의실", "소회의실");
        assertThat(response).extracting(MeetingRoomResponseDTO::getAvailable).containsOnlyNulls();
        verify(meetingRoomRepository, never()).findBookedRoomIds(any(), any(), any());
    }

    @Test
    @DisplayName("시간과 함께 조회하면 겹치는 회의가 있는 회의실만 예약할 수 없다고 표시한다")
    void findMeetingRoomsWithTime() {
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(member));
        given(meetingRoomRepository.findByOrganizationIdOrderByNameAsc(ORGANIZATION_ID))
            .willReturn(List.of(largeRoom, smallRoom));
        given(meetingRoomRepository.findBookedRoomIds(ORGANIZATION_ID, START_AT, END_AT)).willReturn(Set.of(2L));

        List<MeetingRoomResponseDTO> response = meetingRoomService.findMeetingRooms(MEMBER_ID, START_AT, END_AT);

        assertThat(response).extracting(MeetingRoomResponseDTO::getId, MeetingRoomResponseDTO::getAvailable)
            .containsExactly(
                tuple(2L, false),
                tuple(1L, true));
    }

    @Test
    @DisplayName("소속이 없는 회원은 빈 목록을 받는다")
    void findMeetingRoomsWithoutOrganization() {
        ReflectionTestUtils.setField(member, "organization", null);
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(member));

        List<MeetingRoomResponseDTO> response = meetingRoomService.findMeetingRooms(MEMBER_ID, START_AT, END_AT);

        assertThat(response).isEmpty();
        verifyNoInteractions(meetingRoomRepository);
    }

    @Test
    @DisplayName("시작 시간과 종료 시간 중 하나만 보내면 400을 던진다")
    void rejectsOnlyOneTime() {
        assertThatThrownBy(() -> meetingRoomService.findMeetingRooms(MEMBER_ID, START_AT, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> {
                ResponseStatusException error = (ResponseStatusException) exception;
                assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(error.getReason()).isEqualTo("시작 시간과 종료 시간을 함께 보내 주세요.");
            });
        verifyNoInteractions(memberRepository, meetingRoomRepository);
    }

    @Test
    @DisplayName("종료 시간이 시작 시간보다 빠르면 400을 던진다")
    void rejectsInvalidTimeOrder() {
        assertThatThrownBy(() -> meetingRoomService.findMeetingRooms(MEMBER_ID, END_AT, START_AT))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> {
                ResponseStatusException error = (ResponseStatusException) exception;
                assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(error.getReason()).isEqualTo("종료 시간은 시작 시간 이후로 설정해 주세요.");
            });
        verifyNoInteractions(memberRepository, meetingRoomRepository);
    }
}
