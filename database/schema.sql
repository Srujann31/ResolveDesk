CREATE DATABASE IF NOT EXISTS resolvedesk CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE resolvedesk;

CREATE TABLE IF NOT EXISTS employees (
    employee_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(90) NOT NULL,
    email VARCHAR(180) NOT NULL UNIQUE,
    department VARCHAR(40) NOT NULL,
    CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CHECK (department IN ('Engineering','Human Resources','Finance','Operations','Sales'))
);

CREATE TABLE IF NOT EXISTS tickets (
    ticket_id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    title VARCHAR(140) NOT NULL,
    description TEXT NOT NULL,
    category VARCHAR(32) NOT NULL,
    priority VARCHAR(16) NOT NULL DEFAULT 'Medium',
    status VARCHAR(16) NOT NULL DEFAULT 'Open',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    resolved_at DATETIME NULL,
    resolution_notes TEXT NULL,
    FOREIGN KEY (employee_id) REFERENCES employees(employee_id),
    CHECK (CHAR_LENGTH(TRIM(title)) > 0 AND CHAR_LENGTH(TRIM(description)) > 0),
    CHECK (priority IN ('Low','Medium','High','Critical')),
    CHECK (status IN ('Open','In Progress','Resolved')),
    CHECK (category IN ('Hardware','Software','Network','Access and Login','Email','Other')),
    CHECK ((status = 'Resolved') = (resolved_at IS NOT NULL)),
    CHECK (created_at <= updated_at AND (resolved_at IS NULL OR resolved_at BETWEEN created_at AND updated_at)),
    INDEX ix_created (created_at),
    INDEX ix_resolved (resolved_at),
    INDEX ix_queue (status, priority),
    INDEX ix_category (category)
) AUTO_INCREMENT=1001;
