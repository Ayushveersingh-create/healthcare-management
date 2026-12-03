package com.sehatsetu.controller;

import com.sehatsetu.service.FeedbackService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for patient appointment ratings and doctor reviews.
 */
@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping({"", "/submit"})
    public ResponseEntity<Map<String, Object>> submitFeedback(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> req) {
        return ResponseEntity.ok(feedbackService.submitFeedback(authHeader, req));
    }

    @GetMapping({"", "/doctor/{doctor_id}"})
    public ResponseEntity<Map<String, Object>> getDoctorReviews(
            @PathVariable(value = "doctor_id", required = false) Long doctorId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(feedbackService.getDoctorReviews(doctorId, authHeader));
    }
}
