package com.sehatsetu.service;

import com.sehatsetu.exception.BadRequestException;
import com.sehatsetu.exception.UnauthorizedException;
import com.sehatsetu.repository.DoctorRepository;
import com.sehatsetu.repository.FeedbackRepository;
import com.sehatsetu.util.JwtUtil;
import com.sehatsetu.util.ValidationUtil;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Business logic for submitting patient feedback and recalculating doctor ratings.
 */
@Service
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final DoctorRepository doctorRepository;

    public FeedbackService(FeedbackRepository feedbackRepository, DoctorRepository doctorRepository) {
        this.feedbackRepository = feedbackRepository;
        this.doctorRepository = doctorRepository;
    }

    @Transactional
    public Map<String, Object> submitFeedback(String authHeader, Map<String, Object> req) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long patientId = claims.get("user_id", Long.class);
        Long aptId = ValidationUtil.extractLong(req, "appointment_id");
        Integer ratingObj = ValidationUtil.extractInt(req, "rating");
        if (aptId == null || ratingObj == null) {
            throw new BadRequestException("appointment_id and rating are required.");
        }

        int rating = ratingObj;
        if (rating < 1 || rating > 5) {
            throw new BadRequestException("Rating must be between 1 and 5.");
        }
        String comment = req != null && req.get("comment") != null ? String.valueOf(req.get("comment")) : null;

        List<Map<String, Object>> apts = feedbackRepository.findAppointmentForPatient(aptId, patientId);
        if (apts.isEmpty()) {
            throw new BadRequestException("Valid appointment not found.");
        }

        Long doctorId = ((Number) apts.get(0).get("doctor_id")).longValue();
        if (feedbackRepository.existsByAppointmentId(aptId)) {
            throw new BadRequestException("Feedback has already been submitted for this appointment.");
        }

        feedbackRepository.insertFeedback(aptId, patientId, doctorId, rating, comment);
        feedbackRepository.recalculateDoctorRating(doctorId);

        return Map.of("success", true, "message", "Thank you! Your feedback has been recorded.");
    }

    public Map<String, Object> getDoctorReviews(Long doctorId, String authHeader) {
        Long effectiveDoctorId = doctorId;
        if (effectiveDoctorId == null && authHeader != null) {
            Claims claims = JwtUtil.parseToken(authHeader);
            if (claims != null && "DOCTOR".equalsIgnoreCase((String) claims.get("role"))) {
                effectiveDoctorId = doctorRepository.findDoctorIdByUserId(claims.get("user_id", Long.class));
            }
        }

        List<Map<String, Object>> reviews = effectiveDoctorId != null
                ? feedbackRepository.findByDoctorId(effectiveDoctorId)
                : feedbackRepository.findAllReviews();

        return Map.of(
                "reviews", reviews,
                "feedback", reviews,
                "count", reviews.size()
        );
    }
}
