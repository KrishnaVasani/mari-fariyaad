-- ===================================================================
-- Mari-Fariyaad - Gujarat Vidyapith Complaint Management Portal
-- MySQL 8.x Setup & Safe Migration Script
-- ===================================================================
-- Usage:
--   mysql -u root -p < backend/database/marifariyaad_db.sql
-- ===================================================================

CREATE DATABASE IF NOT EXISTS marifariyaad_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE marifariyaad_db;

-- ---------------------------------------------------------------
-- users
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name       VARCHAR(150)  NOT NULL,
    email           VARCHAR(150)  NOT NULL UNIQUE,
    mobile          VARCHAR(20)   NOT NULL,
    gender          VARCHAR(20),
    password_hash   VARCHAR(255)  NOT NULL,
    role            VARCHAR(20)   NOT NULL DEFAULT 'USER',
    campus_role     VARCHAR(50)   DEFAULT 'Student',
    department      VARCHAR(100),
    hostel          VARCHAR(100),
    address         TEXT,
    enabled         BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- pending_registrations (email OTP verification, pre-account-creation)
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pending_registrations (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name        VARCHAR(150) NOT NULL,
    email            VARCHAR(150) NOT NULL,
    mobile           VARCHAR(20)  NOT NULL,
    gender           VARCHAR(20),
    password_hash    VARCHAR(255) NOT NULL,
    role             VARCHAR(20)  NOT NULL DEFAULT 'USER',
    campus_role      VARCHAR(50),
    department       VARCHAR(100),
    hostel           VARCHAR(100),
    address          TEXT,
    otp_hash         VARCHAR(255) NOT NULL,
    otp_expires_at   DATETIME     NOT NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_pending_registrations_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- password_reset_otps
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS password_reset_otps (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    email        VARCHAR(150) NOT NULL,
    otp_hash     VARCHAR(255) NOT NULL,
    expires_at   DATETIME     NOT NULL,
    used         BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_password_reset_otps_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- departments (Official Academic Department Master List)
-- Every department has exactly one assigned ADMIN user (admin_user_id).
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS departments (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    code          VARCHAR(40)   NOT NULL UNIQUE,
    name_en       VARCHAR(150)  NOT NULL,
    name_gu       VARCHAR(150)  NOT NULL,
    name_hi       VARCHAR(150)  NOT NULL,
    display_order INT           NOT NULL,
    active        BOOLEAN       NOT NULL DEFAULT TRUE,
    admin_user_id BIGINT,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_departments_admin FOREIGN KEY (admin_user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- complaints
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaints (
    id                            BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id                     VARCHAR(30)  NOT NULL UNIQUE,
    user_id                       BIGINT       NOT NULL,
    title                         VARCHAR(255) NOT NULL,
    category                      VARCHAR(50)  NOT NULL,
    category_name                 VARCHAR(150),
    location_type                 VARCHAR(50),
    building                      VARCHAR(150),
    floor                         VARCHAR(50),
    room                          VARCHAR(50),
    department                    VARCHAR(150),
    department_code               VARCHAR(40),
    other_department_description  TEXT,
    hostel                        VARCHAR(100),
    description                   TEXT         NOT NULL,
    priority                      VARCHAR(20)  NOT NULL,
    status                        VARCHAR(20)  NOT NULL DEFAULT 'Pending',
    assigned_to                   VARCHAR(150),
    photo_path                    VARCHAR(255),
    photo_original_name           VARCHAR(255),
    video_path                    VARCHAR(255),
    video_original_name           VARCHAR(255),
    submitted_at                  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_complaints_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_complaints_status CHECK (status IN ('Pending','Assigned','In_Progress','Resolved','Rejected')),
    INDEX idx_complaints_user (user_id),
    INDEX idx_complaints_status (status),
    INDEX idx_complaints_ticket (ticket_id),
    INDEX idx_complaints_dept_code (department_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- complaint_timeline
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_timeline (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    complaint_id   BIGINT      NOT NULL,
    status         VARCHAR(20) NOT NULL,
    note           TEXT,
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_timeline_complaint FOREIGN KEY (complaint_id) REFERENCES complaints(id) ON DELETE CASCADE,
    INDEX idx_timeline_complaint (complaint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- contact_inquiries
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS contact_inquiries (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name    VARCHAR(150) NOT NULL,
    email        VARCHAR(150) NOT NULL,
    phone        VARCHAR(20),
    subject      VARCHAR(200) NOT NULL,
    message      TEXT         NOT NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_contact_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- Safe column migrations for existing databases (MySQL 8.x):
-- If upgrading an existing database created before these columns existed,
-- Hibernate ddl-auto=update adds missing columns automatically, or run:
--   ALTER TABLE users ADD COLUMN campus_role VARCHAR(50) DEFAULT 'Student';
--   ALTER TABLE pending_registrations ADD COLUMN campus_role VARCHAR(50);
--   ALTER TABLE departments ADD COLUMN admin_user_id BIGINT;
-- ---------------------------------------------------------------
