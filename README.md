# Mari-Fariyaad (મારી-ફરિયાદ)
**One Platform for Every Campus Complaint**

---

## 1. Project Introduction
**Mari-Fariyaad** is a centralized campus complaint management and estate maintenance portal built for **Gujarat Vidyapith** (*"સા વિદ્યા યા વિમુક્તયે"*). It streamlines reporting, tracking, assignment, and resolution of campus infrastructure, hostel, academic department, and utility maintenance complaints across students, faculty, staff, hostel residents, and authorized personnel.

## 2. Problem Statement
Campus maintenance requests handled through paper registers, phone calls, or fragmented messaging lack transparency, centralized tracking, accountability, and multilingual accessibility. Complainants often have no visibility into ticket progress, and estate administrators lack unified analytics, department-level routing, and exportable audit reports.

## 3. Project Objectives
- Provide a unified, mobile-responsive digital portal for campus complaint submission and live tracking.
- Enforce secure, OTP-verified user registration, password reset, and stateless JWT role-based authentication.
- Support media attachments (photos up to 10 MB, videos up to 50 MB) with strict server-side type and size validation.
- Enforce the Department Master List rule where each official department has exactly one assigned administrator plus a single `"Other"` selection option.
- Deliver full multilingual support in **English**, **Gujarati**, and **Hindi** using local JSON dictionaries without third-party translation APIs.
- Provide an Admin Control Panel with search, multi-criteria filtering, department/user management, analytics, and Excel (`.xlsx`) report export.

## 4. Technologies Used
- **Backend**: Java 17, Spring Boot 3.2.3, Spring Security, JWT (`jjwt` 0.12.5), Spring Data JPA, Hibernate, Spring Mail, Apache POI (`poi-ooxml` 5.2.5), Apache Maven 3.9+
- **Database**: MySQL 8.x, MySQL Connector/J 8.3.0 (`utf8mb4`)
- **Frontend**: HTML5, Thymeleaf, CSS3, Bootstrap 5, Bootstrap Icons, Vanilla JavaScript, Fetch API, JSON i18n (`en.json`, `gu.json`, `hi.json`), Optional Multilingual Virtual Keyboard

## 5. System Architecture
Mari-Fariyaad follows a layered Spring Boot MVC + REST architecture packaged as a single executable JAR:
- **Presentation Layer (`frontend/`)**: HTML5 templates (`frontend/templates/`) and static assets (`frontend/static/css`, `js`, `lang`) bundled onto the classpath at build time via Maven `<resources>` in `backend/pom.xml`.
- **Security Layer (`com.gvp.marifariyaad.security`, `config`)**: Stateless `SecurityFilterChain` with `JwtAuthenticationFilter` validating Bearer tokens and `HttpOnly` `MF_TOKEN` cookies, BCrypt password hashing, and role-based access control (`ROLE_USER`, `ROLE_ADMIN`).
- **Controller Layer (`com.gvp.marifariyaad.controller`)**: REST endpoints (`/api/auth/**`, `/api/complaints/**`, `/api/departments/**`, `/api/admin/**`, `/api/users/**`, `/api/contact`, `/api/public/stats`) and page routes (`PageController`).
- **Service Layer (`com.gvp.marifariyaad.service`)**: Transactional business logic for OTP auth, complaint lifecycle & timeline tracking, secure UUID file storage, department administration, and Apache POI Excel export.
- **Persistence Layer (`com.gvp.marifariyaad.repository`, `entity`)**: Spring Data JPA + Hibernate entities mapped to MySQL 8.x (`users`, `pending_registrations`, `password_reset_otps`, `departments`, `complaints`, `complaint_timeline`, `contact_inquiries`).

## 6. Main Features
- **Authentication & User Management**:
  - OTP-verified email registration for Student, Faculty, Staff, Hostel Resident, Research Scholar, Visitor, and Authorized Person.
  - Resend OTP support for both registration and forgot-password flows, with 10-minute OTP expiry and BCrypt hashing.
  - JWT-based login (with optional "Remember Me" extended token TTL), profile updates, and password change.
- **Complaint Management**:
  - Submit complaints with 20 maintenance categories (including Masonry/Kadiya Kam, Carpentry/Suthari Kam, Water & Plumbing, Gutter/Drainage, Toilet Cleaning, Electrical Work, and Other).
  - Official Department Master List dropdown with single `"Other"` option requiring custom description.
  - Photo (max 10 MB) and Video (max 50 MB) upload with drag-and-drop, client + server MIME/extension checks, and UUID storage.
  - Live status tracking (`Pending` → `Assigned` → `In Progress` → `Resolved` / `Rejected`) with full activity timeline.
- **Admin Panel & Reporting**:
  - Search and filter complaints by ticket ID, email, title, status, department, and priority.
  - View full complaint details (attachments + timeline), assign technicians/departments, update status with remarks.
  - Manage departments (enforcing one assigned administrator per department), view/manage registered users, view contact inquiries, and export filtered reports to `.xlsx` Excel.
- **Multilingual UI**:
  - Instant switching between Gujarati (`gu`), English (`en`), and Hindi (`hi`) persisted in `localStorage` and cookies.

## 7. Database Setup (MySQL)
1. Ensure **MySQL 8.x** is running on `localhost:3307`. 
2. Create the database and schema by running:
   ```bash
   mysql -u root -p < backend/database/marifariyaad_db.sql
   ```
   *(Hibernate `ddl-auto=update` also synchronizes tables automatically once `marifariyaad_db` exists.)*

## 8. Environment Configuration
1. Copy the environment template:
   ```bash
   cd backend
   copy .env.example .env   # On Linux/macOS: cp .env.example .env
   ```
2. Set your environment variables (never commit `.env` or real secrets):
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
   - `JWT_SECRET` (at least 32 characters)
   - `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` (Gmail App Password for real OTP emails)
   - `OTP_CONSOLE_FALLBACK` (`true` for local testing without SMTP; `false` for production)
   - `SEED_ADMIN_PASSWORD` (optional initial password for seeded admin accounts on first startup)

## 9. Backend & Frontend Execution
Because `backend/pom.xml` bundles `frontend/templates` and `frontend/static` onto the Spring Boot classpath, **one single Spring Boot application serves both the frontend UI and backend REST APIs**.

### Run via Maven:
```powershell
cd backend
# Set DB_PASSWORD (and optional SEED_ADMIN_PASSWORD / JWT_SECRET / MAIL_* env vars)
$env:DB_PASSWORD="your_mysql_password"
$env:SEED_ADMIN_PASSWORD="your_initial_admin_password"
mvn spring-boot:run
```

### Or build and run the packaged JAR:
```powershell
cd backend
mvn clean package
java -jar target/mari-fariyaad-1.0.0-SNAPSHOT.jar
```

### Default Application URLs
- **Frontend Portal**: `http://localhost:8080`
- **Admin Login**: `http://localhost:8080/admin-login.html`
- **Backend REST Base**: `http://localhost:8080/api`

## 10. API Overview
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| POST | `/api/auth/register` | Public | Start registration & send email OTP |
| POST | `/api/auth/resend-registration-otp` | Public | Resend registration OTP |
| POST | `/api/auth/verify-registration` | Public | Verify OTP, create user, issue JWT |
| POST | `/api/auth/login` | Public | Authenticate & issue JWT |
| POST | `/api/auth/forgot-password` | Public | Send password reset OTP |
| POST | `/api/auth/verify-reset-otp` | Public | Verify password reset OTP |
| POST | `/api/auth/reset-password` | Public | Reset password with valid OTP |
| POST | `/api/auth/logout` | Public | Clear JWT auth cookie |
| GET | `/api/auth/me` | Authenticated | Get current user profile |
| PUT | `/api/users/me` | Authenticated | Update current user profile |
| POST | `/api/users/me/change-password` | Authenticated | Change password |
| GET | `/api/departments` | Public | List departments (with assigned admin info) |
| POST / PUT | `/api/departments` | ADMIN | Create or update department & single admin |
| POST | `/api/complaints` | Authenticated | Submit complaint with optional photo/video |
| GET | `/api/complaints` | Authenticated | Get current user's complaints |
| GET | `/api/complaints/stats` | Authenticated | Get current user's complaint counts |
| GET | `/api/complaints/search?query=` | Authenticated | Search complaints (own for USER, all for ADMIN) |
| GET | `/api/complaints/{ticketId}` | Owner / ADMIN | Get complaint details & timeline |
| GET | `/api/complaints/admin/all` | ADMIN | List all complaints |
| PUT | `/api/complaints/{ticketId}/status` | ADMIN | Update status, assignee, department & remarks |
| GET | `/api/complaints/admin/export/excel` | ADMIN | Export filtered `.xlsx` Excel report |
| GET / PUT | `/api/admin/users` | ADMIN | View users, manage roles & active status |
| GET | `/api/admin/admins` | ADMIN | List admin accounts for department assignment |
| GET | `/api/admin/contacts` | ADMIN | View submitted contact inquiries |
| POST | `/api/contact` | Public | Submit contact inquiry |
| GET | `/api/public/stats` | Public | Get live campus complaint & department counts |

## 11. Testing Instructions
Run the automated unit and end-to-end integration test suite (uses an isolated H2 MySQL-mode test profile in `src/test/resources/application-test.properties` without altering your MySQL database):
```powershell
cd backend
mvn clean test
```
Build the full JAR package:
```powershell
cd backend
mvn clean package
```

## 12. Known External Dependencies
- **MySQL 8.x Server**: Must be running locally or over the network with valid `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` credentials.
- **SMTP Mail Server**: Outbound OTP email delivery requires valid `MAIL_USERNAME` and `MAIL_PASSWORD` (e.g., a Gmail App Password). When `OTP_CONSOLE_FALLBACK=true` is enabled for local development, OTPs are logged to the backend console if SMTP is unavailable.
