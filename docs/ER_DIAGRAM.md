# SehatSetu — Entity Relationship (ER) Diagram & Schema Reference

This document details the relational SQLite schema used by SehatSetu (`java-backend/data/sehatsetu.db`), including primary keys (`PK`), foreign keys (`FK`), unique constraints (`UK`), and cardinalities.

## ER Diagram

```mermaid
erDiagram
    users ||--o| patient_profiles : "has profile"
    users ||--o| doctor_profiles : "has doctor profile"
    users ||--o{ appointments : "books as patient"
    users ||--o{ appointment_reminders : "receives reminders"
    users ||--o{ medical_records : "owns records"
    users ||--o{ feedback : "submits review"
    users ||--o{ notifications : "receives"
    users ||--o{ audit_logs : "performs action"

    specialities ||--o{ doctor_profiles : "categorizes"
    clinics ||--o{ doctor_profiles : "hosts"
    clinics ||--o{ appointments : "location of"

    doctor_profiles ||--o{ doctor_schedules : "defines weekly slots"
    doctor_profiles ||--o{ doctor_blocked_dates : "blocks leave dates"
    doctor_profiles ||--o{ appointments : "consults in"
    doctor_profiles ||--o{ medical_records : "authors"
    doctor_profiles ||--o{ feedback : "receives rating"

    appointments ||--o| appointment_reminders : "triggers reminder"
    appointments ||--o| medical_records : "produces record"
    appointments ||--o| feedback : "receives feedback"

    users {
        INTEGER id PK
        TEXT email UK
        TEXT password_hash
        TEXT role "PATIENT | DOCTOR | ADMIN"
        TEXT full_name
        TEXT mobile
        TEXT city
        TEXT dob
        TEXT gender
        TEXT blood_group
        TEXT address
        TEXT emergency_contact
        TEXT status "ACTIVE | SUSPENDED | PENDING_VERIFICATION"
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    specialities {
        INTEGER id PK
        TEXT name UK
        TEXT icon
        TEXT description
        TIMESTAMP created_at
    }

    clinics {
        INTEGER id PK
        TEXT name
        TEXT city
        TEXT address
        TEXT phone
        TEXT email
        TIMESTAMP created_at
    }

    doctor_profiles {
        INTEGER id PK
        INTEGER user_id FK "UNIQUE -> users(id)"
        INTEGER speciality_id FK "-> specialities(id)"
        INTEGER clinic_id FK "-> clinics(id)"
        TEXT qualifications
        INTEGER experience_years
        REAL consultation_fee
        TEXT about
        TEXT registration_number UK
        TEXT verification_status "VERIFIED | PENDING | REJECTED"
        REAL avg_rating
        INTEGER total_reviews
    }

    doctor_schedules {
        INTEGER id PK
        INTEGER doctor_id FK "-> doctor_profiles(id)"
        INTEGER day_of_week "0..6"
        TEXT start_time
        TEXT end_time
        INTEGER slot_duration_mins
        TEXT break_start
        TEXT break_end
        INTEGER is_available
    }

    doctor_blocked_dates {
        INTEGER id PK
        INTEGER doctor_id FK "-> doctor_profiles(id)"
        TEXT blocked_date
        TEXT reason
    }

    patient_profiles {
        INTEGER id PK
        INTEGER user_id FK "UNIQUE -> users(id)"
        TEXT blood_group
        TEXT allergies
        TEXT chronic_conditions
        TEXT current_medications
        REAL height_cm
        REAL weight_kg
        INTEGER bp_systolic
        INTEGER bp_diastolic
        INTEGER pulse_rate
        REAL temperature_f
        INTEGER spo2_percent
        TEXT emergency_name
        TEXT emergency_phone
        TEXT emergency_relation
        TIMESTAMP vitals_updated_at
    }

    appointments {
        INTEGER id PK
        TEXT reference_code UK
        INTEGER patient_id FK "-> users(id)"
        INTEGER doctor_id FK "-> doctor_profiles(id)"
        INTEGER clinic_id FK "-> clinics(id)"
        TEXT appointment_date
        TEXT appointment_time
        TEXT mode "IN_CLINIC | VIDEO"
        TEXT status "SCHEDULED | COMPLETED | CANCELLED | NO_SHOW"
        TEXT reason_for_visit
        TEXT cancellation_reason
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    appointment_reminders {
        INTEGER id PK
        INTEGER appointment_id FK "UNIQUE -> appointments(id)"
        INTEGER patient_id FK "-> users(id)"
        TEXT reminder_type "24H_BEFORE | 2H_BEFORE | MANUAL | FOLLOW_UP"
        TEXT channel "IN_APP | EMAIL | SMS"
        TEXT scheduled_for
        TIMESTAMP sent_at
        TEXT status "PENDING | SENT | CONFIRMED | DISMISSED"
        TEXT patient_confirmation "UNCONFIRMED | CONFIRMED | RESCHEDULE_REQUESTED"
        TEXT message
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    medical_records {
        INTEGER id PK
        INTEGER appointment_id FK "UNIQUE -> appointments(id)"
        INTEGER patient_id FK "-> users(id)"
        INTEGER doctor_id FK "-> doctor_profiles(id)"
        TEXT diagnosis_title
        TEXT clinical_notes
        TEXT prescriptions
        TEXT record_type
        TEXT follow_up_date
        TIMESTAMP created_at
    }

    feedback {
        INTEGER id PK
        INTEGER appointment_id FK "UNIQUE -> appointments(id)"
        INTEGER patient_id FK "-> users(id)"
        INTEGER doctor_id FK "-> doctor_profiles(id)"
        INTEGER rating "1..5"
        TEXT comment
        TIMESTAMP created_at
    }

    notifications {
        INTEGER id PK
        INTEGER user_id FK "-> users(id)"
        TEXT title
        TEXT message
        TEXT notification_type
        TEXT target_url
        INTEGER is_read
        TIMESTAMP created_at
    }

    audit_logs {
        INTEGER id PK
        INTEGER user_id FK "-> users(id)"
        TEXT action
        TEXT details
        TEXT ip_address
        TIMESTAMP created_at
    }

    system_settings {
        TEXT key PK
        TEXT value
        TIMESTAMP updated_at
    }
```

## Key Integrity & Indexing Rules

- **Foreign Keys Enforced**: `PRAGMA foreign_keys=ON;` is executed on initialization.
- **Double-Booking Prevention Index**: `CREATE UNIQUE INDEX idx_unique_active_doctor_slot ON appointments(doctor_id, appointment_date, appointment_time) WHERE status = 'SCHEDULED';` guarantees at the database level that two patients cannot book the same active doctor slot simultaneously.
- **One-to-One Clinical Artifacts**: `appointment_id` has a `UNIQUE` constraint in `medical_records`, `feedback`, and `appointment_reminders`.
