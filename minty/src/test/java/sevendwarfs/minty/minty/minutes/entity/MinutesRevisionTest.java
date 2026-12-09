package sevendwarfs.minty.minty.minutes.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import sevendwarfs.minty.minty.meeting.entity.InviteStatus;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;
import sevendwarfs.minty.minty.meeting.entity.ParticipantRole;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.member.entity.MemberStatus;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.meeting;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.member;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.minutesDocument;
import static sevendwarfs.minty.minty.support.MeetingRecordFixtures.participant;

class MinutesRevisionTest {

    @ParameterizedTest
    @EnumSource(value = RevisionChangeType.class, names = {"EDIT", "RESTORE"})
    @DisplayName("사용자가 만든 편집과 되돌리기 기록은 수정자가 필수다")
    void create_editorRequired(RevisionChangeType changeType) {
        // given
        Minutes minutes = Minutes.create(null, MinutesStatus.COMPLETED, minutesDocument(), null);

        // when & then
        assertThatIllegalArgumentException().isThrownBy(() -> {
            if (changeType == RevisionChangeType.EDIT) {
                MinutesRevision.edit(minutes, 2, minutesDocument(), null);
            } else {
                MinutesRevision.restore(minutes, 2, minutesDocument(), null, 1);
            }
        });
    }

    @Test
    @DisplayName("되돌리기 기록은 원래 기록 번호가 필수다")
    void restore_originalRevisionRequired() {
        // given
        Member member = member("host", "홍길동", null, MemberStatus.ACTIVE);
        Meeting meeting = meeting(member, "revision-test");
        MeetingParticipant editor = participant(meeting, member, ParticipantRole.HOST, InviteStatus.ACCEPTED);
        Minutes minutes = Minutes.create(meeting, MinutesStatus.COMPLETED, minutesDocument(), editor);

        // when & then
        assertThatIllegalArgumentException()
                .isThrownBy(() -> MinutesRevision.restore(minutes, 2, minutesDocument(), editor, null));
    }
}

