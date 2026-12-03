package com.sehatsetu.service;

import com.sehatsetu.exception.BadRequestException;
import com.sehatsetu.exception.ForbiddenException;
import com.sehatsetu.exception.ResourceNotFoundException;
import com.sehatsetu.exception.UnauthorizedException;
import com.sehatsetu.repository.AppointmentRepository;
import com.sehatsetu.repository.DoctorRepository;
import com.sehatsetu.repository.MedicalRecordRepository;
import com.sehatsetu.repository.NotificationRepository;
import com.sehatsetu.util.JwtUtil;
import com.sehatsetu.util.ValidationUtil;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Business logic for doctor consultation notes, prescriptions, and patient medical record access control.
 */
@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final NotificationRepository notificationRepository;
    private final ReminderService reminderService;

    public MedicalRecordService(MedicalRecordRepository medicalRecordRepository,
                                AppointmentRepository appointmentRepository,
                                DoctorRepository doctorRepository,
                                NotificationRepository notificationRepository,
                                ReminderService reminderService) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.notificationRepository = notificationRepository;
        this.reminderService = reminderService;
    }

    @Transactional
    public Map<String, Object> addConsultationRecord(String authHeader, Map<String, Object> req) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null || !"DOCTOR".equalsIgnoreCase((String) claims.get("role"))) {
            throw new UnauthorizedException("Only doctors can submit consultation records.");
        }

        Long aptId = ValidationUtil.extractLong(req, "appointment_id");
        if (aptId == null) {
            throw new BadRequestException("appointment_id is required.");
        }

        String diagnosisTitle = (String) req.get("diagnosis_title");
        String clinicalNotes = (String) req.get("clinical_notes");
        String prescriptions = req.get("prescription_notes") != null
                ? (String) req.get("prescription_notes")
                : (String) req.get("prescriptions");
        String recordType = req.get("record_type") != null ? (String) req.get("record_type") : "Consultation";
        String followUpDate = (String) req.get("follow_up_date");

        List<Map<String, Object>> apts = appointmentRepository.findById(aptId);
        if (apts.isEmpty()) {
            throw new BadRequestException("Appointment not found.");
        }

        Map<String, Object> apt = apts.get(0);
        // Always derive patient_id and doctor_id from the persisted appointment to prevent PHI tampering
        Long patientId = ((Number) apt.get("patient_id")).longValue();
        Long doctorId = ((Number) apt.get("doctor_id")).longValue();

        Long myDoctorId = doctorRepository.findDoctorIdByUserId(claims.get("user_id", Long.class));
        if (myDoctorId == null || !myDoctorId.equals(doctorId)) {
            throw new ForbiddenException("You can only submit consultation records for your own appointments.");
        }

        Long recordId = medicalRecordRepository.insertRecord(
                aptId, patientId, doctorId, diagnosisTitle, clinicalNotes, prescriptions, recordType, followUpDate
        );

        appointmentRepository.updateStatus(aptId, "COMPLETED");
        reminderService.dismissReminderForAppointment(aptId);

        notificationRepository.createNotification(
                patientId,
                "New Consultation Record Added",
                "Dr. added clinical notes and prescription for your visit (" + diagnosisTitle + ").",
                "MEDICAL_RECORD",
                "/patient/records"
        );

        return Map.of(
                "success", true,
                "message", "Consultation record saved successfully.",
                "record_id", recordId,
                "id", recordId
        );
    }

    public Map<String, Object> getPatientRecords(String authHeader, Long pathPatientId) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long authUserId = claims.get("user_id", Long.class);
        String role = (String) claims.get("role");
        Long patientId = pathPatientId != null ? pathPatientId : authUserId;

        if ("PATIENT".equalsIgnoreCase(role) && !authUserId.equals(patientId)) {
            throw new ForbiddenException("Access denied. You can only view your own medical records.");
        }

        if ("DOCTOR".equalsIgnoreCase(role)) {
            Long docId = doctorRepository.findDoctorIdByUserId(authUserId);
            if (docId == null) {
                throw new ForbiddenException("Unauthorized medical record access blocked. Doctor profile not found.");
            }
            if (!doctorRepository.hasDoctorAppointmentWithPatient(docId, patientId)) {
                throw new ForbiddenException("Unauthorized medical record access blocked. Doctor has no appointments with this patient.");
            }
        }

        List<Map<String, Object>> rawRecords = medicalRecordRepository.findByPatientId(patientId);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rawRecords) {
            Map<String, Object> map = new HashMap<>(r);
            map.put("speciality", r.get("speciality_name"));
            map.put("hospital_clinic", r.get("clinic_name"));
            Object recordDate = r.get("appointment_date") != null ? r.get("appointment_date") : r.get("created_at");
            map.put("record_date", recordDate);
            map.put("record_date_formatted", ValidationUtil.formatDateIST(recordDate != null ? recordDate.toString() : null));
            map.put("prescription_notes", r.get("prescriptions"));
            if (r.get("follow_up_date") != null) {
                map.put("follow_up_date_formatted", ValidationUtil.formatDateIST((String) r.get("follow_up_date")));
            }
            records.add(map);
        }

        return Map.of("records", records, "count", records.size());
    }

    public Map<String, Object> getSingleRecord(String authHeader, Long recordId) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long authUserId = claims.get("user_id", Long.class);
        String role = (String) claims.get("role");

        List<Map<String, Object>> rawRecords = medicalRecordRepository.findDetailedById(recordId);
        if (rawRecords.isEmpty()) {
            throw new ResourceNotFoundException("Medical record not found.");
        }

        Map<String, Object> record = new HashMap<>(rawRecords.get(0));
        Long recordPatientId = ((Number) record.get("patient_id")).longValue();

        if ("PATIENT".equalsIgnoreCase(role) && !authUserId.equals(recordPatientId)) {
            throw new ForbiddenException("Unauthorized medical record access blocked.");
        }

        if ("DOCTOR".equalsIgnoreCase(role)) {
            Long docId = doctorRepository.findDoctorIdByUserId(authUserId);
            if (docId == null) {
                throw new ForbiddenException("Unauthorized medical record access blocked. Doctor profile not found.");
            }
            if (!doctorRepository.hasDoctorAppointmentWithPatient(docId, recordPatientId)) {
                throw new ForbiddenException("Unauthorized medical record access blocked. Doctor has no appointments with this patient.");
            }
        }

        record.put("speciality", record.get("speciality_name"));
        record.put("hospital_clinic", record.get("clinic_name"));
        Object recordDate = record.get("appointment_date") != null ? record.get("appointment_date") : record.get("created_at");
        record.put("record_date", recordDate);
        record.put("record_date_formatted", ValidationUtil.formatDateIST(recordDate != null ? recordDate.toString() : null));
        record.put("prescription_notes", record.get("prescriptions"));

        return Map.of("record", record);
    }
}
