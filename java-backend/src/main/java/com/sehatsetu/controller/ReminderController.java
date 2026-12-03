package com.sehatsetu.controller;

import com.sehatsetu.service.ReminderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for the Appointment Reminder System.
 * Supports viewing upcoming reminders, sending reminders, batch dispatching, and patient attendance confirmation.
 */
@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @GetMapping({"/my", "/upcoming"})
    public ResponseEntity<Map<String, Object>> getUpcomingReminders(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(reminderService.getUpcomingReminders(authHeader));
    }

    @PostMapping("/send/{appointmentId}")
    public ResponseEntity<Map<String, Object>> sendReminder(
            @PathVariable("appointmentId") Long appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(reminderService.sendManualReminder(authHeader, appointmentId));
    }

    @PostMapping("/dispatch-due")
    public ResponseEntity<Map<String, Object>> dispatchDueReminders(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(reminderService.dispatchDueReminders(authHeader));
    }

    @RequestMapping(value = "/{id}/confirm", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> confirmReminder(
            @PathVariable("id") Long reminderId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(reminderService.confirmReminder(authHeader, reminderId));
    }

    @RequestMapping(value = "/{id}/dismiss", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> dismissReminder(
            @PathVariable("id") Long reminderId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(reminderService.dismissReminder(authHeader, reminderId));
    }
}
