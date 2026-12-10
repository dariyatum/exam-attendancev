# ExamAttend — Examination Attendance Management System

Students record their **examination** attendance by scanning their student ID card with their phone.
The system checks the card, the student's class, the examination registration and the session time window before recording **Present** or **Late**.
Late students submit an explanation (and optionally a letter). The **Academic Administration Office** approves or rejects it.
Students who never scan are marked **Absent** when the session closes.

- **Backend:** Spring Boot 3.5 (Java 21), Spring Security with JWT, JPA/Hibernate, Flyway, H2 (file) or PostgreSQL
- **Frontend:** Next.js 15 (App Router, TypeScript, Tailwind CSS), `html5-qrcode` camera scanning, `qrcode.react` for ID cards

## Run it

Requirements: **Java 21**, **Maven 3.8+**, **Node.js 20+**.

```bash
./start.sh            # builds on first run, then: web app http://localhost:3000, API http://localhost:8081
./start.sh --share    # also prints a public https link (phones need https for the camera)
./start.sh --stop
```

Or run each part yourself during development:

```bash
cd backend  && mvn spring-boot:run          # API on :8081
cd frontend && npm install && npm run dev   # web app on :3000 (forwards /api to :8081)
```

The first start creates the database in `backend/data/` and fills it with demo data.
Delete `backend/data/` to start again from fresh demo data.

### Demo accounts

| Username | Password | Role |
|---|---|---|
| `s2a01` … `s2a06` | `Student@123` | Students, class CS-Y2-A |
| `s2b01` … `s2b06` | `Student@123` | Students, class CS-Y2-B |
| `teacher1`, `teacher2` | `Teacher@123` | Teachers / examination supervisors |
| `office` | `Office@123` | Academic Administration Office (Middle Office) |
| `admin` | `Admin@123` | System administrator |

The demo data contains:
- a CS-Y2-A exam that **started 20 minutes ago**, so scanning now gives Late
- a CS-Y2-B exam that **starts in 5 minutes**, so scanning now gives Present
- yesterday's closed exam, with Present, Late (pending, approved, not submitted) and Absent records
- tomorrow's scheduled exams

**Try a scan without a camera:** log in as `teacher1` and open the active session to see the **exam room code**.
Then log in as `s2a01`, press *Scan my ID card*, and enter the code.
Type the student's card number (shown on *Admin → ID cards* or *My account*) instead of scanning.

## Roles

| Role | Can do |
|---|---|
| **Student** | Exam schedule; scan the ID card for each exam; see attendance status and history; submit a late explanation and upload a letter (PDF/JPG/PNG/WEBP); follow the request status and decision |
| **Teacher / supervisor** | Assigned sessions only; live monitoring of Present / Late / Absent; the room code to show students; late requests and the office's decisions; reports and CSV export for their sessions. **Cannot approve** unless an admin enables *Allow supervising teachers to approve* |
| **Academic Administration Office** | All late requests; search and filters (class, subject, date, status); view uploaded letters; approve or reject with comments (rejection needs a reason); decision history; record paper letters and attach scanned copies; late attendance reports |
| **System administrator** | Users and roles; students (class, ID card, replace or block card); teachers; classes; subjects; exam sessions (date, start/end, deadline, room, supervisor); register students; activate and close sessions; attendance rules; audit log; reports |

## Business rules, and where they are enforced

| Rule | Enforced in |
|---|---|
| Scan only your own, active, registered card | `StudentService.scan` |
| Exam must be for your class, and you must be registered for it | `StudentService.scan` → `WRONG_CLASS`, `NOT_REGISTERED` |
| Session must be ACTIVE and within the window (opens N min before start, closes at the attendance deadline) | `StudentService.windowProblem` |
| Room code shown by the supervisor must match (configurable) | `StudentService.scan` → `WRONG_CHECK_IN_CODE` |
| Scanned ≥ 15 min after start → **Late**, otherwise **Present** (threshold stored per session) | `StudentService.scan` |
| One record per student per session, so duplicate scans are refused | DB `UNIQUE(session_id, student_id)` + check → `DUPLICATE_SCAN` |
| Each subject/session has its own records; scanning one never counts for another | `attendance_records.session_id` |
| No scan when the session closes → **Absent** (manual close, or automatic at the end time) | `SessionService.closeInternal`, `SessionScheduler` |
| Only the office decides (teachers only if the rule allows it) | `LateRequestService.decide` |
| A decision never changes the **Late** status or the original scan time | `AttendanceRecord` scan columns are `updatable = false`; decisions only change `lateRequestStatus` |
| Reviewer, time, comment and history kept; student and supervisor notified | `LateRequestService.decide` |
| Uploads: type detected from the file content (not the name), size limit, random names outside the web root, served with `nosniff` + `sandbox` CSP | `FileStorageService`, `LateRequestController.document` |
| Role-based access on every endpoint; teachers only see their sessions; students only their own data | `SecurityConfig`, `@PreAuthorize`, service checks |
| Important actions written to the audit log | `AuditService` (logins, scans, submissions, decisions, session/user/rule changes, exports) |

### Two status fields

`attendance_status`: `PRESENT` · `LATE` · `ABSENT`

`late_request_status`: `NOT_REQUIRED` · `NOT_SUBMITTED` · `PENDING` · `APPROVED` · `REJECTED`

`NOT_SUBMITTED` is one value beyond the original list. It marks a student who was Late but has not sent an explanation yet. Without it, those students would wrongly look like *Not Required* or *Pending*.

## Database

`backend/src/main/resources/db/migration/V1__schema.sql` defines these tables:

- `roles`, `users`, `students`, `teachers`
- `classes`, `subjects`
- `examination_sessions`, `examination_registrations`, `attendance_records`
- `late_attendance_requests`, `supporting_documents`, `approval_history`
- `notifications`, `audit_logs`, `attendance_rules`

They are linked by foreign keys and protected by unique constraints and indexes.

To use PostgreSQL instead of the built-in H2 file database:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/exam_attendance DB_USER=exam DB_PASSWORD=secret
java -jar backend/target/exam-attendance-1.0.0.jar --spring.profiles.active=postgres
```

For production, set `JWT_SECRET` (32+ random characters) and `SEED_DEMO_DATA=false`.

## Project layout

```
backend/
  src/main/java/com/exam/attendance/
    domain/    JPA entities and enums
    repo/      Spring Data repositories
    service/   business rules (scan, late requests, sessions, reports, users, audit, files)
    web/       REST controllers and error handling
    security/  JWT and the current-user helper
    config/    security config, demo data seeder, auto-close scheduler
  src/main/resources/db/migration/   Flyway SQL schema
frontend/
  src/app/         pages per role: student/, teacher/, office/, admin/, login, account
  src/components/  shared UI (layout, scanner, roster, reports, request views)
  src/lib/         API client, auth context, types
scripts/api_smoke_test.py   end-to-end check of the business rules against a fresh database
```
