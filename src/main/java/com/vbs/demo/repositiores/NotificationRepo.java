package com.vbs.demo.repositiores;

import com.vbs.demo.models.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepo extends JpaRepository<Notification,Integer> {
    List<Notification> findAllByUserIdOrderByCreatedAtDesc(int userId);

    List<Notification> findAllByUserIdAndIsReadFalse(int userId);

    long countByUserIdAndIsReadFalse(int userId);
}
