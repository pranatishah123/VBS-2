package com.vbs.demo.controller;

import com.vbs.demo.models.Notification;
import com.vbs.demo.repositiores.NotificationRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@CrossOrigin(origins = "*")
public class NotificationController {

    @Autowired
    NotificationRepo notificationRepo;

    // ─────────────────────────────────────────
    // Get all notifications for a user
    // ─────────────────────────────────────────

    @GetMapping("/notifications/{userId}")
    public List<Notification> getNotifications(@PathVariable int userId)
    {
        return notificationRepo.findAllByUserIdOrderByCreatedAtDesc(userId);
    }

    // ─────────────────────────────────────────
    // Get unread count for bell badge
    // ─────────────────────────────────────────

    @GetMapping("/notifications/unread-count/{userId}")
    public long getUnreadCount(@PathVariable int userId)
    {
        return notificationRepo.countByUserIdAndIsReadFalse(userId);
    }

    // ─────────────────────────────────────────
    // Mark all as read
    // ─────────────────────────────────────────

    @PostMapping("/notifications/mark-read/{userId}")
    public String markAllRead(@PathVariable int userId)
    {
        List<Notification> unread = notificationRepo.findAllByUserIdAndIsReadFalse(userId);
        unread.forEach(n -> n.setRead(true));
        notificationRepo.saveAll(unread);
        return "All notifications marked as read";
    }
}