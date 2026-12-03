package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for user notifications.
 */
@Repository
@SuppressWarnings("null")
public class NotificationRepository {

    private final JdbcTemplate jdbcTemplate;

    public NotificationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void createNotification(Long userId, String title, String message, String type, String targetUrl) {
        jdbcTemplate.update(
                "INSERT INTO notifications (user_id, title, message, notification_type, target_url) VALUES (?, ?, ?, ?, ?)",
                userId, title, message, type, targetUrl
        );
    }

    public List<Map<String, Object>> findByUserId(Long userId) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM notifications WHERE user_id = ? ORDER BY created_at DESC",
                userId
        );
    }

    public int countUnreadByUserId(Long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0",
                Integer.class, userId
        );
        return count != null ? count : 0;
    }

    public void markAsRead(Long notificationId, Long userId) {
        jdbcTemplate.update(
                "UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?",
                notificationId, userId
        );
    }

    public void markAllAsRead(Long userId) {
        jdbcTemplate.update(
                "UPDATE notifications SET is_read = 1 WHERE user_id = ?",
                userId
        );
    }
}
