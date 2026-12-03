package com.sehatsetu.controller;

import com.sehatsetu.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for user notifications and read-state acknowledgements.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("")
    public ResponseEntity<Map<String, Object>> getNotifications(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(notificationService.getNotifications(authHeader));
    }

    @RequestMapping(value = "/{id}/read", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> markAsRead(
            @PathVariable("id") Long id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(notificationService.markAsRead(authHeader, id));
    }

    @RequestMapping(value = "/read-all", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> markAllAsRead(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(notificationService.markAllAsRead(authHeader));
    }
}
