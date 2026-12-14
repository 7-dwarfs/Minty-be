package sevendwarfs.minty.minty.notification.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import sevendwarfs.minty.minty.notification.entity.Notification;

/**
 * 알림과 읽음 상태를 저장하고 조회합니다.
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @EntityGraph(attributePaths = "meeting")
    List<Notification> findByReceiverIdOrderByCreatedAtDescIdDesc(Long receiverId);

    @EntityGraph(attributePaths = "meeting")
    List<Notification> findByReceiverIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(Long receiverId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notification n where n.id = :id")
    Optional<Notification> findForReadUpdate(Long id);
}
