package sevendwarfs.minty.minty.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.notification.entity.Notification;

/**
 * 알림과 읽음 상태를 저장하고 조회합니다.
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {
}
