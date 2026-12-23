# Verification record

Tested on Windows 11 using Corretto JDK 21.0.13, Maven 3.9.9, MySQL Community Server 8.4.4 and installed Chrome driven by Playwright. The application and test server used different schemas. No mock API or substitute database was used.

## Observed results

| Area | Evidence |
|---|---|
| Setup | Created the schema and imported 15 employees and 50 tickets. SQL returned 14 Open, 8 In Progress, 28 Resolved. Only resolved rows had resolution timestamps. |
| Build and startup | `mvn.cmd package` succeeded. Java served the static UI and APIs. A second Java instance used a separate test schema. |
| HTTP checks | **67 assertions passed** after the final build, including expected HTTP statuses. See [ApiChecks.java](../src/test/java/desk/ApiChecks.java). This is an explicit test program, separate from Maven's package phase. |
| Dashboard and reports | Dashboard matched SQL totals. Nine unresolved critical or high tickets. The average was independently recomputed from the sample rows. SQL returned 41,382.8571 seconds at verification. Report breakdowns each summed to 50. |
| Ticket operations | Checked creation, required fields, unknown options, long input, bad foreign key, malformed JSON, request size, invalid IDs, updates, priority, notes, status, resolution, preserving a resolution time, reopening and deletion. |
| Queue and employees | Checked ID, name and title search, combined filters, invalid sort, oldest-first ordering, pagination, unique email conflict, employee create/edit and counts before and after ticket deletion. |
| Reports and CSV | Checked an empty interval, null average, reversed dates, today's inclusive interval and export escaping for formula-like input, commas, quotes and line breaks. Chrome downloaded an empty-range CSV containing only its header. |
| Persistence | Restarted the test Java process and read back the same saved employee ID and name. |
| Database unavailable | Started a separate app instance pointing at an unused MySQL port. GET /api/dashboard returned 500 with a general connection message and no stack trace or credentials. |
| Browser | Exercised all four navigation links, sidebar collapse, urgent queue, metric navigation, sort, tab and page controls, ticket validation, create/edit/delete, cancel deletion, safe text display, directory search, employee create/edit, linked ticket counts and reports. No page exceptions or console errors in the final normal workflow. |
| Keyboard and layout | Ctrl+K, arrows, Enter, Escape and N worked. Captured and inspected nine views at each of 1440×900, 1366×768, 1920×1080 and 390×844. No final measured horizontal page, table or tab overflow at these widths. |

The first mobile pass showed a clipped tab, uneven action alignment and unlabeled counts. Adjusted tab spacing and row layout and added units. Moved timestamps beside the details text, anchored form actions and fixed the default Enter action that could close a newly opened search result. Reviewed revised captures. [Selected screenshots](screenshots) include all nine desktop states and three mobile views.

**Scope.** No physical phone, macOS Cmd key, Firefox, Safari, full screen reader audit, exhaustive control permutations, load test or simultaneous edit test. No production security assessment. A fresh installation using the interactive Windows installers was not tested. The actual run used portable binaries. The screenshots show sample data as of import.

## Check CSV formatting without MySQL

From the repository root in PowerShell, compile the tests and run [CsvCellChecks](../src/test/java/desk/CsvCellChecks.java) with JDK 21.

```powershell
mvn.cmd test-compile
java -cp "target/test-classes;target/classes" desk.CsvCellChecks
```

Expect `19 CSV cell checks passed`. Each check compares the exact field text returned by `ReportDAO.cell`, including quotes, line breaks and apostrophes before formula-like values. The checks need no database credentials or running server. The HTTP suite below covers the complete export endpoint.

## Repeat the HTTP checks

Use a **disposable** MySQL instance or a fresh schema named deskqa. Tests write data. Each successful run leaves a fictional employee. The created ticket is deleted. Never run the test against your working database. The checks assume the unmodified sample tickets.

From the root in PowerShell, with the README tools installed, create test scripts with the schema name changed. Only use this on a server where deskqa does not already exist.

```powershell
mvn.cmd package
(Get-Content database/schema.sql -Raw).Replace('resolvedesk','deskqa') | Set-Content target/qa-schema.sql -Encoding ascii
(Get-Content database/seed.sql -Raw).Replace('resolvedesk','deskqa') | Set-Content target/qa-seed.sql -Encoding ascii
mysql.exe --host=127.0.0.1 --port=3306 --user=root --password
```

At the MySQL prompt, assuming the local desk account from the README exists, run

```sql
SOURCE target/qa-schema.sql
SOURCE target/qa-seed.sql
GRANT SELECT, INSERT, UPDATE, DELETE ON deskqa.* TO 'desk'@'127.0.0.1';
EXIT
```

Start the QA instance in its own shell.

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/deskqa?connectTimeout=2500&socketTimeout=6000'
$env:DB_USER = 'desk'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'MySQL desk password' -AsSecureString)).Password
$env:PORT = '8081'
java -cp "target/classes;target/dependency/*" desk.Main
```

In another terminal at the repository root with JDK 21 available, confirm port 8081 is the QA instance and run

```powershell
$env:DESK_TEST_DB = 'yes'
java -cp "target/test-classes;target/classes;target/dependency/*" desk.ApiChecks
```

The final line should read `67 checks passed`. A failure names the check. Inspect the first failure before rerunning. A stopped run can leave a test ticket. Use another fresh sample if needed.

## Manual checklist for the next change

- [ ] Start the server and compare Overview totals to `SELECT status, COUNT(*) FROM tickets GROUP BY status;`.
- [ ] Open Needs attention, verify priorities and statuses, follow View all, clear filters and navigate with metric buttons.
- [ ] Search by title, ID and employee. Combine status, department, category and priority. Check counts, ordering, page boundaries and page size.
- [ ] Search for a nonexistent title. Clear it and confirm the queue returns.
- [ ] Try Ctrl/Cmd+K, arrows, Enter, Escape and N. Type n inside a form. Verify focus remains in the dialog and returns on close.
- [ ] Try blank and whitespace-only fields. Create a ticket, verify the derived department and reload.
- [ ] Edit priority, status and notes. Resolve, edit notes, then reopen. Check timestamps in details and in SQL.
- [ ] Start deletion, cancel, reopen the same ticket and confirm deletion. Verify its ID returns 404.
- [ ] Add an employee, attempt a duplicate email, edit the department and check that linked ticket counts match.
- [ ] Apply a single-day interval, a range without tickets and a reversed interval. Verify the average and CSV rows. Reset to All time.
- [ ] Confirm that a failed save retains form data. Simulate an unreachable DB using an unused port on a separate app instance. Restart Java and confirm stored changes persist.
- [ ] Check all links, icon controls, hover hints, Tab order, reduced motion, mobile drawer, table wrapping and the browser console. Compare with the saved captures.
