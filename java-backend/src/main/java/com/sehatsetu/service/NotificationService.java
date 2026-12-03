package com.sehatsetu.service;

import com.sehatsetu.exception.UnauthorizedException;
import com.sehatsetu.repository.NotificationRepository;
import com.sehatsetu.util.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Business logic for fetching and acknowledging user notifications.
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public Map<String, Object> getNotifications(String authHeader) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long userId = claims.get("user_id", Long.class);
        List<Map<String, Object>> notifications = notificationRepository.findByUserId(userId);
        int unreadCount = notificationRepository.countUnreadByUserId(userId);

        return Map.of(
                "unread_count", unreadCount,
                "notifications", notifications
        );
    }

    public Map<String, Object> markAsRead(String authHeader, Long notificationId) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long userId = claims.get("user_id", Long.class);
        notificationRepository.markAsRead(notificationId, userId);

        return Map.of("success", true, "message", "Notification marked as read.");
    }

    public Map<String, Object> markAllAsRead(String authHeader) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long userId = claims.get("user_id", Long.class);
        notificationRepository.markAllAsRead(userId);

        return Map.of("success", true, "message", "All notifications marked as read.");
    }
}
