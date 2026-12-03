package com.sehatsetu.service;

import com.sehatsetu.exception.BadRequestException;
import com.sehatsetu.exception.ConflictException;
import com.sehatsetu.exception.ForbiddenException;
import com.sehatsetu.exception.ResourceNotFoundException;
import com.sehatsetu.exception.UnauthorizedException;
import com.sehatsetu.repository.NotificationRepository;
import com.sehatsetu.repository.UserRepository;
import com.sehatsetu.util.JwtUtil;
import com.sehatsetu.util.PasswordUtil;
import com.sehatsetu.util.ValidationUtil;
import io.jsonwebtoken.Claims;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Business logic for authentication, registration, JWT verification, and profile management.
 */
@Service
public class AuthService {

    // shortcut: in-memory failure counter, resets on restart and is per-process; upgrade to a persistent store if this ever runs multi-instance
    private static final ConcurrentHashMap<String, Integer> LOGIN_FAILURES = new ConcurrentHashMap<>();

    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;

    public AuthService(UserRepository userRepository, NotificationRepository notificationRepository) {
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
    }

    public Claims requireAuth(String authHeader) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Invalid or expired authorization token.");
        }
        return claims;
    }

    public Map<String, Object> demoLogin(Map<String, String> request) {
        String roleParam = request != null ? request.get("role") : null;
        if (roleParam == null || roleParam.isBlank()) {
            throw new BadRequestException("Role is required.");
        }

        String roleUpper = roleParam.trim().toUpperCase();
        Map<String, String> roleEmailMap = Map.of(
                "PATIENT", "aarav.singh@gmail.com",
                "DOCTOR", "ananya.sharma@sehatsetu.in",
                "ADMIN", "admin@sehatsetu.in"
        );

        String reqEmail = request.get("email");
        String targetEmail = (reqEmail != null && !reqEmail.trim().isEmpty())
                ? reqEmail.trim().toLowerCase()
                : roleEmailMap.get(roleUpper);

        if (targetEmail == null) {
            throw new BadRequestException("Invalid demo role or email address.");
        }

        List<Map<String, Object>> users = userRepository.findAuthUserByEmail(targetEmail);
        if (users.isEmpty()) {
            throw new ResourceNotFoundException("Demo account not found in database.");
        }

        Map<String, Object> user = new HashMap<>(users.get(0));
        String pwHash = (String) user.remove("password_hash");

        String password = request.get("password");
        if (password == null || password.isEmpty()) {
            throw new UnauthorizedException("Password required for " + roleUpper + " login access.");
        }
        if (!PasswordUtil.verifyPassword(password, pwHash)) {
            throw new UnauthorizedException("Incorrect password for " + roleUpper + " login. Please enter the valid password.");
        }

        Long userId = ((Number) user.get("id")).longValue();
        String token = JwtUtil.generateToken(userId, targetEmail, (String) user.get("role"));

        return Map.of(
                "success", true,
                "message", "Demo login successful.",
                "access_token", token,
                "token_type", "bearer",
                "user", user
        );
    }

    public Map<String, Object> login(Map<String, String> request) {
        String email = request != null ? request.get("email") : null;
        String password = request != null ? request.get("password") : null;

        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            throw new BadRequestException("Email and password are required.");
        }

        String failKey = email.trim().toLowerCase();
        if (LOGIN_FAILURES.getOrDefault(failKey, 0) >= 5) {
            throw new ConflictException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed login attempts. Please try again later.");
        }

        List<Map<String, Object>> users = userRepository.findAuthUserByEmail(email.trim());
        if (users.isEmpty()) {
            LOGIN_FAILURES.merge(failKey, 1, Integer::sum);
            throw new UnauthorizedException("Invalid email or password. Please verify your credentials.");
        }

        Map<String, Object> user = new HashMap<>(users.get(0));
        String pwHash = (String) user.remove("password_hash");

        if (!PasswordUtil.verifyPassword(password, pwHash)) {
            LOGIN_FAILURES.merge(failKey, 1, Integer::sum);
            throw new UnauthorizedException("Invalid email or password. Please verify your credentials.");
        }
        LOGIN_FAILURES.remove(failKey);

        if ("SUSPENDED".equalsIgnoreCase((String) user.get("status"))) {
            throw new ForbiddenException("Your account has been suspended. Please contact administrator.");
        }

        Long userId = ((Number) user.get("id")).longValue();
        String token = JwtUtil.generateToken(userId, (String) user.get("email"), (String) user.get("role"));

        return Map.of(
                "success", true,
                "message", "Login successful.",
                "access_token", token,
                "token_type", "bearer",
                "user", user
        );
    }

    @Transactional
    public Map<String, Object> register(Map<String, Object> request) {
        if (request == null) {
            throw new BadRequestException("Registration payload is required.");
        }
        String email = request.get("email") != null ? request.get("email").toString() : null;
        String password = request.get("password") != null ? request.get("password").toString() : null;
        String fullName = request.get("full_name") != null ? request.get("full_name").toString() : null;

        if (email == null || password == null || fullName == null || fullName.isBlank()) {
            throw new BadRequestException("Email, password, and full_name are required.");
        }
        ValidationUtil.validateEmail(email);
        ValidationUtil.validatePassword(password);

        String normalizedEmail = email.toLowerCase().trim();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BadRequestException("Email address is already registered.");
        }

        String mobile = (String) request.get("mobile");
        String city = (String) request.get("city");
        String dob = (String) request.get("dob");
        String gender = (String) request.get("gender");
        String bloodGroup = (String) request.get("blood_group");
        String address = (String) request.get("address");
        String emergencyContact = (String) request.get("emergency_contact");

        String pwHash = PasswordUtil.hashPassword(password);
        Long newUserId = userRepository.insertPatientUser(
                normalizedEmail, pwHash, fullName.trim(), mobile, city, dob, gender, bloodGroup, address, emergencyContact
        );

        userRepository.insertInitialPatientProfile(newUserId, bloodGroup, emergencyContact);
        notificationRepository.createNotification(
                newUserId,
                "Welcome to SehatSetu!",
                "Your patient account has been created. You can now search top Indian doctors and book consultations.",
                "SYSTEM",
                "/patient/dashboard"
        );

        String token = JwtUtil.generateToken(newUserId, normalizedEmail, "PATIENT");
        Map<String, Object> userSummary = new HashMap<>();
        userSummary.put("id", newUserId);
        userSummary.put("email", normalizedEmail);
        userSummary.put("role", "PATIENT");
        userSummary.put("full_name", fullName.trim());
        userSummary.put("city", city);

        return Map.of(
                "success", true,
                "message", "Registration successful. Welcome to SehatSetu!",
                "access_token", token,
                "token_type", "bearer",
                "user", userSummary
        );
    }

    public Map<String, Object> getCurrentUserProfile(String authHeader) {
        Claims claims = requireAuth(authHeader);
        Long userId = claims.get("user_id", Long.class);

        List<Map<String, Object>> users = userRepository.findPublicUserById(userId);
        if (users.isEmpty()) {
            throw new ResourceNotFoundException("User account not found.");
        }

        Map<String, Object> user = new HashMap<>(users.get(0));
        String role = (String) user.get("role");

        if ("PATIENT".equalsIgnoreCase(role)) {
            List<Map<String, Object>> profiles = userRepository.findPatientProfileByUserId(userId);
            user.put("patient_profile", profiles.isEmpty() ? Map.of() : profiles.get(0));
        } else if ("DOCTOR".equalsIgnoreCase(role)) {
            List<Map<String, Object>> profiles = userRepository.findDoctorProfileDetailsByUserId(userId);
            user.put("doctor_profile", profiles.isEmpty() ? Map.of() : profiles.get(0));
        }

        return user;
    }

    @Transactional
    public Map<String, Object> updateProfile(String authHeader, Map<String, Object> req) {
        Claims claims = requireAuth(authHeader);
        Long userId = claims.get("user_id", Long.class);

        String fullName = (String) req.get("full_name");
        String mobile = (String) req.get("mobile");
        String city = (String) req.get("city");
        String dob = (String) req.get("dob");
        String gender = (String) req.get("gender");
        String bloodGroup = (String) req.get("blood_group");
        String address = (String) req.get("address");
        String emergencyContact = (String) req.get("emergency_contact");

        userRepository.updateUserBasicProfile(userId, fullName, mobile, city, dob, gender, bloodGroup, address, emergencyContact);

        String role = (String) claims.get("role");
        if ("PATIENT".equalsIgnoreCase(role)) {
            String allergies = (String) req.get("allergies");
            String chronicConditions = req.get("chronic_conditions") != null
                    ? (String) req.get("chronic_conditions")
                    : (String) req.get("medical_history");
            String currentMedications = (String) req.get("current_medications");
            String emergencyName = (String) req.get("emergency_name");
            String emergencyPhone = req.get("emergency_phone") != null
                    ? (String) req.get("emergency_phone")
                    : emergencyContact;
            String emergencyRelation = (String) req.get("emergency_relation");

            Double heightCm = req.get("height_cm") != null
                    ? ValidationUtil.extractDouble(req, "height_cm")
                    : ValidationUtil.extractDouble(req, "height");
            Double weightKg = req.get("weight_kg") != null
                    ? ValidationUtil.extractDouble(req, "weight_kg")
                    : ValidationUtil.extractDouble(req, "weight");
            Integer bpSys = ValidationUtil.extractInt(req, "bp_systolic");
            Integer bpDia = ValidationUtil.extractInt(req, "bp_diastolic");
            Integer pulseRate = req.get("pulse_rate") != null
                    ? ValidationUtil.extractInt(req, "pulse_rate")
                    : ValidationUtil.extractInt(req, "pulse");
            Double tempF = req.get("temperature_f") != null
                    ? ValidationUtil.extractDouble(req, "temperature_f")
                    : ValidationUtil.extractDouble(req, "temperature");
            Integer spo2Percent = req.get("spo2_percent") != null
                    ? ValidationUtil.extractInt(req, "spo2_percent")
                    : ValidationUtil.extractInt(req, "spo2");

            userRepository.upsertPatientProfile(
                    userId, bloodGroup, allergies, chronicConditions, currentMedications,
                    heightCm, weightKg, bpSys, bpDia, pulseRate, tempF, spo2Percent,
                    emergencyName, emergencyPhone, emergencyRelation
            );
        }

        return Map.of("success", true, "message", "Profile updated successfully.");
    }
}
