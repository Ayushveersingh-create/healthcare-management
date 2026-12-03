# Teamwork & Collaboration — SehatSetu Project

> **Important Note:** Before submitting or presenting, confirm that the responsibilities listed below match the actual work performed by each member, and attach your real **GitHub commit history** (`git log --stat`), **collaboration screenshots** (WhatsApp/Discord/GitHub PRs/Issues), and **Team Contribution slide**.

## Team Members & Responsibilities

| Team Member | Role | Assigned Responsibilities & Modules |
| :--- | :--- | :--- |
| **Ayushveer Singh** | Team Leader & Project Integration | Overall architecture coordination, Spring Boot configuration (`application.properties`, `WebConfig`), JWT authentication integration (`JwtUtil`), global exception handling (`GlobalExceptionHandler`), end-to-end integration, and `README.md` documentation. |
| **Shailesh Singh Yadav** | Backend Development | REST Controllers (`controller/*`), Service layer (`service/*`), appointment booking/slot collision logic, and the **Appointment Reminder System** (`ReminderService`, `ReminderController`, `@Scheduled` dispatch). |
| **Ni Tin Per Mawi** | Frontend & UI Testing | SPA UI (`frontend/index.html`, `frontend/css/custom.css`, `frontend/js/*`), Patient/Doctor/Admin dashboard workflows, Appointment Reminders & Attendance Confirmation UI, and end-to-end UI workflow verification. |
| **Prabhat Kumar Ranjan** | Database Design & Testing | SQLite schema & seed design (`DatabaseInitializer`), JDBC Repository/DAO layer (`repository/*`), Entity-Relationship Diagram (`docs/ER_DIAGRAM.md`), JDBC connectivity checks (`DatabaseConnectivityTest`), and Maven JUnit/MockMvc test suite. |

## Checklist for Submission (External Evidence)

1. **Team Contribution Slide**: Add a slide summarizing the 4-member table above alongside your architecture and Appointment Reminder demo.
2. **GitHub Commit History**: Initialize/push to GitHub with commits authored by all 4 team members:
   ```powershell
   git init
   git add .
   git commit -m "chore: initial SehatSetu layered Spring Boot + SQLite platform"
   ```
   *(Capture a screenshot of `Insights -> Contributors` or `Commits` on GitHub showing each member's commits.)*
3. **Collaboration Screenshots**: Include 2–3 screenshots of team task coordination (GitHub Issues/PR reviews, Discord/Slack/WhatsApp discussions, or standup notes).
4. **Individual Responsibilities**: Ensure each member can explain and demonstrate the module(s) listed under their name during viva/evaluation.
