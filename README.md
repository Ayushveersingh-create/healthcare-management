# SehatSetu — Healthcare Appointment, Clinical Records & Reminder Platform

**SehatSetu** (*"Better Care. Simpler Healthcare."*) is a full-stack healthcare appointment booking, clinical consultation, and patient reminder platform built with **Java 17**, **Spring Boot 3.3.4**, **SQLite (JDBC)**, and a **Vanilla JavaScript / Tailwind CSS SPA**.

---

## 1. Architecture & Project Structure

The backend follows a strict **Controller → Service → Repository (DAO) → Model** layered architecture with centralized `@ControllerAdvice` exception handling and externalized configuration:

```text
java-backend/src/main/java/com/sehatsetu/
├── SehatsetuBackendApplication.java   # Spring Boot entry point (@EnableScheduling)
├── config/
│   ├── DatabaseInitializer.java       # SQLite schema creation, PRAGMA WAL/FKs, seed data
│   └── WebConfig.java                 # Externalized CORS policy & SPA static fallback
├── controller/                        # REST API endpoints (zero SQL/JdbcTemplate)
│   ├── AdminController.java
│   ├── AppointmentController.java
│   ├── AuthController.java
│   ├── DoctorController.java
│   ├── FeedbackController.java
│   ├── MedicalRecordController.java
│   ├── MetaController.java
│   ├── NotificationController.java
│   └── ReminderController.java        # Appointment Reminder System endpoints
├── service/                           # Business logic, RBAC, validation, @Transactional
│   ├── AdminService.java
│   ├── AppointmentService.java
│   ├── AuthService.java
│   ├── DoctorService.java
│   ├── FeedbackService.java
│   ├── MedicalRecordService.java
│   ├── MetaService.java
│   ├── NotificationService.java
│   └── ReminderService.java           # Automated & manual reminder dispatch + confirmation
├── repository/                        # JDBC DAO layer (parameterized SQL queries)
│   ├── AdminRepository.java
│   ├── AppointmentRepository.java
│   ├── DoctorRepository.java
│   ├── FeedbackRepository.java
│   ├── MedicalRecordRepository.java
│   ├── MetaRepository.java
│   ├── NotificationRepository.java
│   ├── ReminderRepository.java
│   └── UserRepository.java
├── model/                             # Domain models & standardized ApiError
│   ├── ApiError.java
│   ├── Appointment.java
│   ├── AppointmentReminder.java
│   ├── AuditLog.java
│   ├── Clinic.java
│   ├── DoctorProfile.java
│   ├── DoctorSchedule.java
│   ├── Feedback.java
│   ├── MedicalRecord.java
│   ├── Notification.java
│   ├── Speciality.java
│   └── User.java
├── exception/                         # Global @ControllerAdvice exception handling
│   ├── ApiException.java
│   ├── BadRequestException.java
│   ├── ConflictException.java
│   ├── ForbiddenException.java
│   ├── GlobalExceptionHandler.java
│   ├── ResourceNotFoundException.java
│   └── UnauthorizedException.java
└── util/
    ├── JwtUtil.java                   # HMAC-SHA JWT issuing/parsing (config-driven)
    ├── PasswordUtil.java              # BCrypt password hashing & verification
    └── ValidationUtil.java            # IST date/time formatting & input validation
```

---

## 2. Database Design & ER Diagram (SQLite + JDBC)

The database (`java-backend/data/sehatsetu.db`) enables `PRAGMA journal_mode=WAL;` and `PRAGMA foreign_keys=ON;` via `sqlite-jdbc` and `JdbcTemplate`.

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
        TEXT role
        TEXT full_name
        TEXT mobile
        TEXT city
        TEXT status
    }
    specialities {
        INTEGER id PK
        TEXT name UK
        TEXT icon
        TEXT description
    }
    clinics {
        INTEGER id PK
        TEXT name
        TEXT city
        TEXT address
        TEXT phone
    }
    doctor_profiles {
        INTEGER id PK
        INTEGER user_id FK
        INTEGER speciality_id FK
        INTEGER clinic_id FK
        TEXT qualifications
        INTEGER experience_years
        REAL consultation_fee
        TEXT registration_number UK
        TEXT verification_status
        REAL avg_rating
    }
    doctor_schedules {
        INTEGER id PK
        INTEGER doctor_id FK
        INTEGER day_of_week
        TEXT start_time
        TEXT end_time
        INTEGER slot_duration_mins
        TEXT break_start
        TEXT break_end
        INTEGER is_available
    }
    doctor_blocked_dates {
        INTEGER id PK
        INTEGER doctor_id FK
        TEXT blocked_date
        TEXT reason
    }
    patient_profiles {
        INTEGER id PK
        INTEGER user_id FK
        TEXT blood_group
        TEXT allergies
        TEXT chronic_conditions
        INTEGER bp_systolic
        INTEGER bp_diastolic
        INTEGER pulse_rate
    }
    appointments {
        INTEGER id PK
        TEXT reference_code UK
        INTEGER patient_id FK
        INTEGER doctor_id FK
        INTEGER clinic_id FK
        TEXT appointment_date
        TEXT appointment_time
        TEXT mode
        TEXT status
        TEXT reason_for_visit
    }
    appointment_reminders {
        INTEGER id PK
        INTEGER appointment_id FK
        INTEGER patient_id FK
        TEXT reminder_type
        TEXT channel
        TEXT scheduled_for
        TIMESTAMP sent_at
        TEXT status
        TEXT patient_confirmation
        TEXT message
    }
    medical_records {
        INTEGER id PK
        INTEGER appointment_id FK
        INTEGER patient_id FK
        INTEGER doctor_id FK
        TEXT diagnosis_title
        TEXT clinical_notes
        TEXT prescriptions
        TEXT follow_up_date
    }
    feedback {
        INTEGER id PK
        INTEGER appointment_id FK
        INTEGER patient_id FK
        INTEGER doctor_id FK
        INTEGER rating
        TEXT comment
    }
    notifications {
        INTEGER id PK
        INTEGER user_id FK
        TEXT title
        TEXT message
        TEXT notification_type
        INTEGER is_read
    }
    audit_logs {
        INTEGER id PK
        INTEGER user_id FK
        TEXT action
        TEXT details
        TEXT ip_address
    }
    system_settings {
        TEXT key PK
        TEXT value
        TIMESTAMP updated_at
    }
```

---

## 3. Configuration Management (Outside Java Source Code)

All runtime settings are stored in `java-backend/src/main/resources/application.properties` and support environment variable overrides (see `.env.example`):

| Property | Env Variable | Default | Purpose |
| :--- | :--- | :--- | :--- |
| `server.port` | `SERVER_PORT` | `8000` | HTTP port for backend + SPA frontend |
| `spring.datasource.url` | `SEHATSETU_DB_URL` | `jdbc:sqlite:data/sehatsetu.db` | SQLite JDBC connection URL |
| `sehatsetu.jwt.secret` | `SEHATSETU_JWT_SECRET` | *(external config value)* | HMAC-SHA key for JWT signing |
| `sehatsetu.jwt.expiration-ms` | `SEHATSETU_JWT_EXPIRATION_MS` | `86400000` | Token validity (24 hours) |
| `sehatsetu.cors.allowed-origins` | `SEHATSETU_CORS_ORIGINS` | `http://localhost:*,http://127.0.0.1:*` | Allowed CORS origin patterns |
| `sehatsetu.reminders.lookahead-hours` | `SEHATSETU_REMINDER_HOURS` | `48` | Auto-reminder dispatch window |

---

## 4. Innovation Feature: Appointment Reminder System

SehatSetu includes an end-to-end **Appointment Reminder & Attendance Confirmation System**:
- **Automatic Scheduling**: Booking or rescheduling an appointment automatically registers a reminder in `appointment_reminders`.
- **Scheduled & On-Demand Dispatch**: A background `@Scheduled` task (and manual **"Send Reminder"** / **"Dispatch Due Reminders (48h)"** buttons in Doctor and Admin consoles) sends real-time notifications (`notification_type = 'REMINDER'`) with appointment **date**, **12-hour time**, **doctor**, and **clinic**.
- **Patient Dashboard Widget**: Displays upcoming appointment date, time, countdown (`Today` / `Tomorrow` / `In X days`), reminder status (`PENDING`, `SENT`, `CONFIRMED`), and a one-click **"Confirm Attendance"** action that updates both the patient's status and notifies the doctor.

**Endpoints (`/api/reminders`):**
- `GET /api/reminders/my` — Patient/Doctor/Admin upcoming reminders list & summary counts
- `POST /api/reminders/send/{appointmentId}` — Doctor/Admin sends an immediate reminder to the patient
- `POST /api/reminders/dispatch-due` — Batch-dispatches reminders for upcoming appointments within 48h
- `PUT /api/reminders/{id}/confirm` — Patient confirms attendance
- `PUT /api/reminders/{id}/dismiss` — Patient dismisses a reminder

---

## 5. Prerequisites, Setup & Execution

### Prerequisites
- **Java 17+** (`java -version`)
- **Python 3.10+** (optional, for `run.py` and `test_sehatsetu.py` with `httpx`)

### Run the Application
From `d:\JAVA\java-backend`:
```powershell
.\mvnw.cmd spring-boot:run
```
Or from the project root (`d:\JAVA`):
```powershell
python run.py
```
Open in browser: **http://127.0.0.1:8000**

### Demo Credentials
| Role | Email | Password |
| :--- | :--- | :--- |
| **Patient** | `aarav.singh@gmail.com` | `Patient@123` |
| **Doctor** | `ananya.sharma@sehatsetu.in` | `Doctor@123` |
| **Admin** | `admin@sehatsetu.in` | `Admin@123` |

### Run Tests
1. **Maven JUnit & MockMvc Integration Suite**:
   ```powershell
   cd d:\JAVA\java-backend
   .\mvnw.cmd test
   ```
2. **JDBC Health Endpoint** (while app is running):
   ```powershell
   curl http://127.0.0.1:8000/api/health
   ```
3. **End-to-End Python API Suite** (while app is running):
   ```powershell
   cd d:\JAVA
   pip install -r requirements.txt
   python test_sehatsetu.py
   ```

---

## 6. Dependency Configuration (`pom.xml`)

| Dependency | Version | Purpose |
| :--- | :--- | :--- |
| `spring-boot-starter-web` | 3.3.4 | Embedded Tomcat, Spring MVC REST controllers, `@ControllerAdvice` |
| `spring-boot-starter-jdbc` | 3.3.4 | `JdbcTemplate`, `DataSource`, HikariCP pooling, `@Transactional` |
| `org.xerial:sqlite-jdbc` | 3.46.0.0 | SQLite JDBC driver |
| `org.mindrot:jbcrypt` | 0.4 | BCrypt password hashing |
| `io.jsonwebtoken:jjwt-*` | 0.12.5 | JWT generation & HMAC-SHA verification |
| `spring-boot-starter-test` | 3.3.4 | JUnit 5, MockMvc, AssertJ test runner |

---

## 7. Database Schema Dump (SQLite DDL)

Schema initialization is automated at startup by `DatabaseInitializer.java` with `PRAGMA journal_mode=WAL;` and `PRAGMA foreign_keys=ON;`:

```sql
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    email TEXT UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    role TEXT CHECK(role IN ('PATIENT', 'DOCTOR', 'ADMIN')) NOT NULL,
    full_name TEXT NOT NULL,
    mobile TEXT, city TEXT, dob TEXT, gender TEXT, blood_group TEXT,
    address TEXT, emergency_contact TEXT,
    status TEXT CHECK(status IN ('ACTIVE', 'SUSPENDED', 'PENDING_VERIFICATION')) DEFAULT 'ACTIVE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS specialities (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT UNIQUE NOT NULL,
    icon TEXT,
    description TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS clinics (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL, city TEXT NOT NULL, address TEXT NOT NULL,
    phone TEXT, email TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS doctor_profiles (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER UNIQUE NOT NULL,
    speciality_id INTEGER NOT NULL,
    clinic_id INTEGER NOT NULL,
    qualifications TEXT NOT NULL,
    experience_years INTEGER NOT NULL,
    consultation_fee REAL NOT NULL,
    about TEXT,
    registration_number TEXT UNIQUE NOT NULL,
    verification_status TEXT CHECK(verification_status IN ('VERIFIED', 'PENDING', 'REJECTED')) DEFAULT 'VERIFIED',
    avg_rating REAL DEFAULT 5.0,
    total_reviews INTEGER DEFAULT 0,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (speciality_id) REFERENCES specialities(id),
    FOREIGN KEY (clinic_id) REFERENCES clinics(id)
);

CREATE TABLE IF NOT EXISTS doctor_schedules (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    doctor_id INTEGER NOT NULL,
    day_of_week INTEGER CHECK(day_of_week BETWEEN 0 AND 6) NOT NULL,
    start_time TEXT NOT NULL, end_time TEXT NOT NULL,
    slot_duration_mins INTEGER DEFAULT 30,
    break_start TEXT, break_end TEXT,
    is_available INTEGER DEFAULT 1,
    FOREIGN KEY (doctor_id) REFERENCES doctor_profiles(id) ON DELETE CASCADE,
    UNIQUE(doctor_id, day_of_week)
);

CREATE TABLE IF NOT EXISTS doctor_blocked_dates (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    doctor_id INTEGER NOT NULL,
    blocked_date TEXT NOT NULL,
    reason TEXT,
    FOREIGN KEY (doctor_id) REFERENCES doctor_profiles(id) ON DELETE CASCADE,
    UNIQUE(doctor_id, blocked_date)
);

CREATE TABLE IF NOT EXISTS patient_profiles (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER UNIQUE NOT NULL,
    blood_group TEXT, allergies TEXT, chronic_conditions TEXT, current_medications TEXT,
    height_cm REAL, weight_kg REAL, bp_systolic INTEGER, bp_diastolic INTEGER,
    pulse_rate INTEGER, temperature_f REAL, spo2_percent INTEGER,
    emergency_name TEXT, emergency_phone TEXT, emergency_relation TEXT,
    vitals_updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS appointments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reference_code TEXT UNIQUE NOT NULL,
    patient_id INTEGER NOT NULL,
    doctor_id INTEGER NOT NULL,
    clinic_id INTEGER NOT NULL,
    appointment_date TEXT NOT NULL,
    appointment_time TEXT NOT NULL,
    mode TEXT CHECK(mode IN ('IN_CLINIC', 'VIDEO')) NOT NULL,
    status TEXT CHECK(status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')) DEFAULT 'SCHEDULED',
    reason_for_visit TEXT,
    cancellation_reason TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (patient_id) REFERENCES users(id),
    FOREIGN KEY (doctor_id) REFERENCES doctor_profiles(id),
    FOREIGN KEY (clinic_id) REFERENCES clinics(id)
);

CREATE TABLE IF NOT EXISTS appointment_reminders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    appointment_id INTEGER UNIQUE NOT NULL,
    patient_id INTEGER NOT NULL,
    reminder_type TEXT CHECK(reminder_type IN ('24H_BEFORE', '2H_BEFORE', 'MANUAL', 'FOLLOW_UP')) DEFAULT '24H_BEFORE',
    channel TEXT CHECK(channel IN ('IN_APP', 'EMAIL', 'SMS')) DEFAULT 'IN_APP',
    scheduled_for TEXT NOT NULL,
    sent_at TIMESTAMP,
    status TEXT CHECK(status IN ('PENDING', 'SENT', 'CONFIRMED', 'DISMISSED')) DEFAULT 'PENDING',
    patient_confirmation TEXT CHECK(patient_confirmation IN ('UNCONFIRMED', 'CONFIRMED', 'RESCHEDULE_REQUESTED')) DEFAULT 'UNCONFIRMED',
    message TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (appointment_id) REFERENCES appointments(id) ON DELETE CASCADE,
    FOREIGN KEY (patient_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS medical_records (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    appointment_id INTEGER UNIQUE NOT NULL,
    patient_id INTEGER NOT NULL,
    doctor_id INTEGER NOT NULL,
    diagnosis_title TEXT NOT NULL, clinical_notes TEXT NOT NULL, prescriptions TEXT,
    record_type TEXT DEFAULT 'Consultation', follow_up_date TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (appointment_id) REFERENCES appointments(id),
    FOREIGN KEY (patient_id) REFERENCES users(id),
    FOREIGN KEY (doctor_id) REFERENCES doctor_profiles(id)
);

CREATE TABLE IF NOT EXISTS feedback (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    appointment_id INTEGER UNIQUE NOT NULL,
    patient_id INTEGER NOT NULL,
    doctor_id INTEGER NOT NULL,
    rating INTEGER CHECK(rating BETWEEN 1 AND 5) NOT NULL,
    comment TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (appointment_id) REFERENCES appointments(id),
    FOREIGN KEY (patient_id) REFERENCES users(id),
    FOREIGN KEY (doctor_id) REFERENCES doctor_profiles(id)
);

CREATE TABLE IF NOT EXISTS notifications (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    title TEXT NOT NULL, message TEXT NOT NULL,
    notification_type TEXT DEFAULT 'SYSTEM', target_url TEXT,
    is_read INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER, action TEXT NOT NULL, details TEXT, ip_address TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS system_settings (
    key TEXT PRIMARY KEY, value TEXT NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

---

## 8. Server Deployment Steps (Production / Standalone JAR)

1. Set production environment variables (never use the dev JWT secret in production):
   ```powershell
   $env:SEHATSETU_JWT_SECRET = "<strong-64-char-random-secret>"
   $env:SEHATSETU_DB_URL = "jdbc:sqlite:data/sehatsetu.db"
   $env:SERVER_PORT = "8000"
   ```
2. Build the executable Spring Boot fat JAR:
   ```powershell
   cd d:\JAVA\java-backend
   .\mvnw.cmd clean package
   ```
3. Run the packaged server from `java-backend/` (so `file:../frontend/` resolves `frontend/`):
   ```powershell
   java -jar target/sehatsetu-backend-0.0.1-SNAPSHOT.jar
   ```
4. Verify health: `http://127.0.0.1:8000/api/health`.

---

## 9. Teamwork & Collaboration Reference

> Note: Update the table below to reflect the verified commits and actual contributions of each member before submission.

| Team Member | Suggested Responsibility | Mapped Project Artifacts |
| :--- | :--- | :--- |
| **Ayushveer Singh** | Team Leader, project integration | Spring Boot integration, `WebConfig`, `JwtUtil`, `GlobalExceptionHandler`, `README.md` |
| **Shailesh Singh Yadav** | Backend development | `controller/*`, `service/*`, `ReminderService`, `ReminderController` |
| **Ni Tin Per Mawi** | Frontend and UI testing | `frontend/index.html`, `frontend/js/*`, Patient/Doctor/Admin UI & Reminder Dashboard testing |
| **Prabhat Kumar Ranjan** | Database design and testing | `DatabaseInitializer`, `repository/*`, ER diagram, `DatabaseConnectivityTest`, JUnit/Maven test suite |
