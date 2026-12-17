package sevendwarfs.minty.minty.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import sevendwarfs.minty.minty.meeting.entity.Meeting;
import sevendwarfs.minty.minty.member.entity.AuthProvider;
import sevendwarfs.minty.minty.member.entity.Member;
import sevendwarfs.minty.minty.notification.dto.NotificationResponse;
import sevendwarfs.minty.minty.notification.entity.Notification;
import sevendwarfs.minty.minty.notification.entity.NotificationType;
import sevendwarfs.minty.minty.notification.repository.NotificationRepository;

@SpringBootTest
@ActiveProfiles("test")
class NotificationPersistenceTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @Transactional
    @DisplayName("수신자마다 읽지 않은 알림을 저장한다")
    void createNotification_savesForEachReceiver() {
        // given
        Member actor = member("actor");
        Member first = member("first");
        Member second = member("second");
        entityManager.persist(actor);
        entityManager.persist(first);
        entityManager.persist(second);
        LocalDateTime startAt = LocalDateTime.of(2026, 12, 15, 14, 0);
        Meeting meeting = Meeting.builder().host(actor).title("회의").location("회의실")
                .maxParticipants(5).startAt(startAt).endAt(startAt.plusHours(1)).build();
        entityManager.persist(meeting);

        // when
        NotificationResponse firstResponse = notificationService.createNotification(
                first, meeting, actor, NotificationType.MEETING_INVITED, "회의에 초대되었습니다.");
        NotificationResponse secondResponse = notificationService.createNotification(
                second, meeting, actor, NotificationType.MEETING_INVITED, "회의에 초대되었습니다.");
        entityManager.flush();
        entityManager.clear();

        // then
        Notification firstStored = notificationRepository.findById(firstResponse.getNotificationId()).orElseThrow();
        Notification secondStored = notificationRepository.findById(secondResponse.getNotificationId()).orElseThrow();
        assertThat(firstStored.getReceiver().getId()).isEqualTo(first.getId());
        assertThat(secondStored.getReceiver().getId()).isEqualTo(second.getId());
        assertThat(firstStored.getMeeting().getId()).isEqualTo(meeting.getId());
        assertThat(firstStored.getActor().getId()).isEqualTo(actor.getId());
        assertThat(firstStored.getReadAt()).isNull();
        assertThat(secondStored.getReadAt()).isNull();
        assertThat(firstResponse.getCreatedAt()).isNotNull();
        assertThat(firstResponse.getMeetingId()).isEqualTo(meeting.getId());
    }

    @Test
    @DisplayName("외부 트랜잭션이 롤백되면 저장한 알림도 롤백된다")
    void createNotification_rollsBackWithOuterTransaction() {
        // given
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        AtomicReference<Long> notificationId = new AtomicReference<>();

        // when
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            Member receiver = member("rollback");
            entityManager.persist(receiver);
            NotificationResponse response = notificationService.createNotification(
                    receiver, null, null, NotificationType.MEETING_INVITED, "테스트 알림");
            notificationId.set(response.getNotificationId());
            throw new IllegalStateException("롤백 확인");
        })).isInstanceOf(IllegalStateException.class).hasMessage("롤백 확인");

        // then
        assertThat(notificationId.get()).isNotNull();
        assertThat(notificationRepository.findById(notificationId.get())).isEmpty();
    }

    private Member member(String providerId) {
        return Member.builder().provider(AuthProvider.KAKAO).providerId(providerId).name("회원").build();
    }
}
