# Architecture and reading order

Start with the two diagrams in the [README](../README.md).

| Path | What to inspect |
|---|---|
| `database/schema.sql` and `seed.sql` | Tables, foreign key, indexes and fictional examples |
| `src/main/java/desk/Main.java` | Entry point, local HTTP routes, JSON, errors and static file handling |
| `DBConnection.java` | Environment settings and one JDBC connection per API request |
| `Ticket.java` and `Employee.java` | Private fields, constructors and access methods |
| `TicketService.java` | Valid text, choices, IDs, names and emails |
| `TicketFilter.java` | Predicates, bound values, status counts and allowed sorts |
| `TicketDAO.java` and `EmployeeDAO.java` | CRUD, JOINs, generated keys and the resolution transition |
| `ReportDAO.java` | Daily events, aggregates, date bounds and CSV escaping |
| `Problem.java` | An expected request failure with HTTP status and field |
| `src/main/resources/static/` | index.html shell, mark.svg, style.css, app.js and browser dependencies |
| `src/test/java/desk/ApiChecks.java` | Standalone real HTTP tests |
| `pom.xml` | Java version, dependencies and package step |

## Request boundaries

`Main.main` binds 127.0.0.1 and starts eight worker threads. All paths enter `handle`. The server checks Host and Origin, sends a same-origin content policy and serves only a single safe filename with a known extension from the static classpath. API paths dispatch by resource, method and optional numeric ID. GET uses query parameters. Body parsing enforces JSON and a 64 KiB limit.

For writes, the service creates a validated object. A DAO binds values, executes SQL and reads the joined row back. JDBC auto-commit makes each write statement atomic. The resolution timestamp changes inside the same UPDATE as status. A later read can see another user's edits. Multi-query reports can also see concurrent changes between statements. A real shared deployment could add consistent snapshots for reporting and version checks for edits.

## Data choices

- Employee details are stored once. An inner join retrieves them alongside tickets. A left join retains employees with zero tickets.
- MySQL generates times in its session time zone. The browser displays the database wall clock. Keep the demo on one local time zone.
- Date filters use an inclusive lower bound and an exclusive next-day bound. Null durations are ignored by AVG. JavaScript fills missing calendar days with zero counts.
- The activity query unions creation events and current resolution events. The mini charts count tickets created each day grouped by their **current** status. They cannot reconstruct historical backlog.
- MySQL indexes support joins, dates, status and priority. Substring matching uses LOCATE and can scan rows. For larger datasets, measure query plans before changing indexes.

## Browser state

Navigation uses hash links. `refresh` fetches just the selected page. A request counter prevents a slow earlier response from replacing newer results. Native dialogs manage focus and Escape. Text in templates passes through `esc`. User data stays in MySQL. The browser keeps only temporary UI state in memory.

CSV values are quoted, inner quotes doubled and formula-like leading characters prefixed with an apostrophe. This changes the exported representation of those cells, leaving stored text untouched.
