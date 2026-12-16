package sevendwarfs.minty.minty.meeting.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MeetingRequestDTOValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    @DisplayName("예약 요청의 안건이 최대 글자 수면 통과한다")
    void createAcceptsMaxAgenda() {
        MeetingCreateRequestDTO request = createRequest("가".repeat(MeetingCreateRequestDTO.MAX_AGENDA_LENGTH));

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("예약 요청의 안건이 최대 글자 수를 넘으면 안내 문구와 함께 실패한다")
    void createRejectsTooLongAgenda() {
        MeetingCreateRequestDTO request = createRequest("가".repeat(MeetingCreateRequestDTO.MAX_AGENDA_LENGTH + 1));

        assertAgendaViolation(validator.validate(request));
    }

    @Test
    @DisplayName("수정 요청의 안건이 최대 글자 수를 넘으면 안내 문구와 함께 실패한다")
    void updateRejectsTooLongAgenda() {
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setAgenda("가".repeat(MeetingCreateRequestDTO.MAX_AGENDA_LENGTH + 1));

        assertAgendaViolation(validator.validate(request));
    }

    @Test
    @DisplayName("예약 요청의 최대 인원이 주최자 포함 15명이면 통과한다")
    void createAcceptsMaxParticipants() {
        MeetingCreateRequestDTO request = createRequest("주간 안건");
        request.setMaxParticipants(MeetingCreateRequestDTO.MAX_PARTICIPANTS);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("예약 요청의 최대 인원이 15명을 넘으면 안내 문구와 함께 실패한다")
    void createRejectsTooManyParticipants() {
        MeetingCreateRequestDTO request = createRequest("주간 안건");
        request.setMaxParticipants(MeetingCreateRequestDTO.MAX_PARTICIPANTS + 1);

        assertParticipantsViolation(validator.validate(request));
    }

    @Test
    @DisplayName("수정 요청의 최대 인원이 15명을 넘으면 안내 문구와 함께 실패한다")
    void updateRejectsTooManyParticipants() {
        MeetingUpdateRequestDTO request = new MeetingUpdateRequestDTO();
        request.setMaxParticipants(MeetingCreateRequestDTO.MAX_PARTICIPANTS + 1);

        assertParticipantsViolation(validator.validate(request));
    }

    private MeetingCreateRequestDTO createRequest(String agenda) {
        MeetingCreateRequestDTO request = new MeetingCreateRequestDTO();
        request.setTitle("주간 회의");
        request.setLocation("강남역 스터디카페");
        request.setStartAt(LocalDateTime.of(2026, 12, 20, 14, 0));
        request.setEndAt(LocalDateTime.of(2026, 12, 20, 15, 0));
        request.setMaxParticipants(4);
        request.setAgenda(agenda);
        return request;
    }

    private <T> void assertParticipantsViolation(Set<ConstraintViolation<T>> violations) {
        assertThat(violations).singleElement().satisfies(violation -> {
            assertThat(violation.getPropertyPath().toString()).isEqualTo("maxParticipants");
            assertThat(violation.getMessage()).isEqualTo("최대 참여 인원은 주최자를 포함해 15명까지 설정할 수 있습니다.");
        });
    }

    private <T> void assertAgendaViolation(Set<ConstraintViolation<T>> violations) {
        assertThat(violations).singleElement().satisfies(violation -> {
            assertThat(violation.getPropertyPath().toString()).isEqualTo("agenda");
            assertThat(violation.getMessage()).isEqualTo("1,000자 이내로 입력해 주세요.");
        });
    }
}
