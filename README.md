# <img src="src/main/resources/static/mark.svg" width="32" alt=""> ResolveDesk

A local IT helpdesk for a single support team. Employees report problems, the team works a prioritized queue, and a shared database keeps requests, progress and resolution notes together.

![ResolveDesk overview](docs/screenshots/overview.png)

## Why build it?

A request sent through chat or email can lose its owner, urgency and outcome. This project gives every issue a searchable ID, ties it to an employee and measures how long completed work took. Its second goal is to make the entire path from browser input to a database row easy to trace in an interview.

- **Overview** shows all-time counts, seven days of creation and resolution activity, current priority distribution, recent tickets and unresolved high or critical issues. The small lines group daily creations by current status. Hover the main chart for daily counts.
- **All Tickets** combines search, count tabs, department, category, priority, sorting and pagination. Open a row for details. Use Edit ticket to change status or record a resolution.
- **Employees** shows department, email and ticket counts. Select a person to inspect their requests. Add and edit employees without duplicating their details on every ticket.
- **Reports** filters by inclusive creation dates, computes time to resolution and exports the matching rows as CSV. Apply dates before exporting.
- Press **Ctrl/Cmd + K** for ticket search, **↑/↓** and **Enter** to choose a result, **N** to create a ticket, or **Escape** to dismiss an overlay.

[Ticket queue](docs/screenshots/tickets.png) · [Filtered](docs/screenshots/filtered.png) · [Search](docs/screenshots/search.png) · [Create](docs/screenshots/create.png) · [Details](docs/screenshots/details.png) · [Directory](docs/screenshots/employees.png) · [Reports](docs/screenshots/reports.png) · [Mobile](docs/screenshots/mobile-tickets.png)

## How it fits together

```mermaid
flowchart LR
  B["Browser · HTML, CSS, JavaScript"] -->|HTTP and JSON| M["Main · Java 21 HttpServer"]
  M -->|Static files| B
  M --> V["TicketService · validation"]
  V --> D["TicketDAO and EmployeeDAO"]
  M --> R["ReportDAO"]
  D -->|JDBC| DB[(MySQL)]
  R -->|JDBC| DB
```

Maven builds the app. Gson handles JSON and Connector/J implements JDBC. Chart.js 4.4.9, Lucide 0.468.0 and Inter from Fontsource Variable 5.2.5 are bundled locally with [licenses](docs/licenses). No JavaScript build step is required.

```mermaid
erDiagram
    EMPLOYEES ||--o{ TICKETS : reports
    EMPLOYEES {
      INT employee_id PK
      VARCHAR name
      VARCHAR email UK
      VARCHAR department
    }
    TICKETS {
      INT ticket_id PK
      INT employee_id FK
      VARCHAR title
      TEXT description
      VARCHAR category
      VARCHAR priority
      VARCHAR status
      DATETIME created_at
      DATETIME updated_at
      DATETIME resolved_at
      TEXT resolution_notes
    }
```

A ticket needs one existing employee. An employee can have zero tickets. MySQL enforces unique email addresses, allowed values and coherent timestamps. The relationship uses the numeric ID even if the employee's email changes. Reports use the employee's **current** department. See [schema.sql](database/schema.sql) for field lengths, defaults, checks and indexes.

## Windows setup for a fresh checkout

Use PowerShell from the repository root. These instructions assume local MySQL on port 3306 and HTTP on 8080. If either port is taken, choose a free one and adjust the relevant settings. Never load the optional sample into an existing work database.

1. Install a 64-bit **JDK 21** or extract a JDK archive. Set `JAVA_HOME` to the folder that contains `bin\javac.exe`.
2. Extract **Apache Maven 3.9.9**. Add the JDK and Maven bin directories to PATH.
3. Install **MySQL Community Server 8.4** with the command-line client. Configure a local server on TCP 3306, set a root password and start the service using MySQL Configurator. Keep the password private.
4. For example, if the extracted folders have these names, set the paths for this terminal and check them.

```powershell
$env:JAVA_HOME = 'C:\Tools\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;C:\Tools\apache-maven-3.9.9\bin;C:\Program Files\MySQL\MySQL Server 8.4\bin;$env:Path"
java -version
javac -version
mvn.cmd -version
mysql.exe --version
mysql.exe --host=127.0.0.1 --port=3306 --user=root --password
```

At the MySQL prompt, use a fresh local password in place of the placeholder. The second SOURCE command is optional and runs **once**. Omit it for an empty workspace. The application never imports SQL at startup.

```sql
SOURCE database/schema.sql
SOURCE database/seed.sql
CREATE USER 'desk'@'127.0.0.1' IDENTIFIED BY 'REPLACE_WITH_YOUR_OWN_RANDOM_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON resolvedesk.* TO 'desk'@'127.0.0.1';
SELECT status, COUNT(*) FROM resolvedesk.tickets GROUP BY status;
EXIT
```

The sample has 15 fictional employees across five departments, with 14 open, 8 in progress and 28 resolved tickets. Dates are relative to import time. Add an employee first if you skipped the sample.

### Build and run

Back in PowerShell, enter the **desk** account password when prompted. The environment variables last for this shell. [.env.example](.env.example) documents the names. Java reads the environment directly.

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/resolvedesk?connectTimeout=2500&socketTimeout=6000'
$env:DB_USER = 'desk'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'MySQL desk password' -AsSecureString)).Password
$env:PORT = '8080'
mvn.cmd package
java -cp "target/classes;target/dependency/*" desk.Main
```

Open [http://127.0.0.1:8080](http://127.0.0.1:8080). Use Ctrl+C to stop a foreground server. Repeat the environment settings in a new terminal. Rebuild after changing source or static files. Internet access is needed for uncached Maven dependencies. Do not open index.html directly.

### Verify the connection

Java can serve the page even when MySQL is unavailable. Leave the server running and open a second PowerShell window. This read-only check asks Java for ticket counts through JDBC. If you changed the HTTP port, replace `8080` in the URL.

```powershell
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/dashboard' -ErrorAction Stop |
    Select-Object total, resolved
```

| Result | What to check |
|---|---|
| `50` total and `28` resolved | The counts match a fresh sample import. They change as you work. |
| `0` total and `0` resolved | Java can read the database. There are no tickets yet. If you skipped the sample, add an employee first. |
| Connection refused | Check the Java terminal and use the port printed at startup. If 8080 is occupied, set `$env:PORT='8085'` before starting Java. |
| HTTP 500 with “Cannot access MySQL” | Check the MySQL service, port and account. Confirm `DB_URL`, `DB_USER` and `DB_PASSWORD` were set in the terminal that launched Java. Restart Java after changing them. |

To check MySQL directly, run `mysql.exe --host=127.0.0.1 --port=3306 --user=desk --password resolvedesk` using your database port. At the MySQL prompt, run `SELECT COUNT(*), COUNT(resolved_at) FROM tickets;`. The two counts should match the API for the same database.

## HTTP API

Send JSON with `Content-Type: application/json`. Successful reads and updates return 200, creation returns 201 and deletion returns an empty 204. Errors have an `error` message and sometimes a `field`. Codes include 400 for invalid data, 404 for unknown IDs, 405 for an unsupported method, 409 for a duplicate email, 413 above 64 KiB and 500 for database or server failure.

| Path | Methods | Behavior |
|---|---|---|
| `/api/tickets` | GET, POST | List with `items, total, counts, page, size` or create an open ticket |
| `/api/tickets/{id}` | GET, PUT, DELETE | Read, replace editable fields or permanently remove one record |
| `/api/employees` | GET, POST | Array with ticket counts or create using `name, email, department` |
| `/api/employees/{id}` | GET, PUT | Read or replace an employee |
| `/api/dashboard` | GET | Counts, activity, recent and urgent queues |
| `/api/reports` | GET | Totals, averageSeconds and four breakdowns |
| `/api/reports.csv` | GET | CSV for the same creation-date range |

Use numeric IDs in paths. Ticket parameters are `q` (ID, title or employee), `employeeId`, `department`, `status`, `category`, `priority`, `urgent=true`, `sort` (newest, oldest, priority, updated), `page` (starts at 1) and `size` (1–100, default 10). Status tab counts include all other filters. Employee search accepts `q` for name or email and `department`. Both reports accept optional `from` and `to` in YYYY-MM-DD. MySQL local calendar dates apply.

Example POST body for a seeded workspace. PUT also takes `status` and optional `resolutionNotes`. Omitting notes on PUT clears them.

```json
{"employeeId":1,"title":"VPN drops","description":"Fails after login","category":"Network","priority":"High"}
```

## Study and verification

- [Architecture and source map](docs/ARCHITECTURE.md)
- [Beginner walkthrough](docs/PROJECT_EXPLAINED.md)
- [Interview practice](docs/INTERVIEW_PREPARATION.md)
- [Executed checks, repeatable test commands and manual checklist](docs/TESTING.md)

## Boundaries and next steps

This is an unauthenticated loopback-only portfolio demo. Anyone with local access can edit or delete records. Use fictional data. Production would need identity, authorization, HTTPS, auditing, backups, secrets management and a security review. There is no ticket history, concurrency conflict detection or background refresh. Reopening clears the resolution time, so past resolution counts can change. Exports are assembled in memory for small datasets. Useful next improvements include lifecycle history, streamed CSV and conflict detection.
