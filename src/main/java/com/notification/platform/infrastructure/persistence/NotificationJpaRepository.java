package com.notification.platform.infrastructure.persistence;

import com.notification.platform.domain.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, UUID> {
    
    @Query("SELECT n FROM NotificationEntity n WHERE n.userId = :userId AND n.channel = :channel AND n.createdAt >= :since")
    List<NotificationEntity> findByUserIdAndChannel(@Param("userId") String userId, 
                                                     @Param("channel") String channel, 
                                                     @Param("since") Instant since);
    
    @Query("SELECT n FROM NotificationEntity n WHERE n.status = :status")
    List<NotificationEntity> findByStatus(@Param("status") com.notification.platform.domain.model.NotificationStatus status);
    
    @Query("SELECT n FROM NotificationEntity n WHERE n.scheduleAt <= :before AND n.status IN ('QUEUED', 'DELAYED')")
    List<NotificationEntity> findScheduledNotifications(@Param("before") Instant before);
    
    @Query("SELECT n FROM NotificationEntity n WHERE n.userId = :userId AND n.message = :message AND n.createdAt >= :since")
    List<NotificationEntity> findByUserIdAndMessage(@Param("userId") String userId, 
                                                     @Param("message") String message, 
                                                     @Param("since") Instant since);
}

