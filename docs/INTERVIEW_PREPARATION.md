# Interview preparation

Use these as practice scripts. Change them to match what you have personally read, tested and modified. For a graduate engineering interview, be ready to show a small working feature and explain one design decision in depth.

## 30 seconds

“ResolveDesk is a local IT helpdesk for recording employee issues, prioritizing the queue and tracking resolutions. The browser uses plain JavaScript to call Java HTTP endpoints. JDBC stores the information in MySQL. My favorite demonstration is resolving a ticket, refreshing the report and reopening the ticket to see why its resolution time must be cleared. I used AI assistance during development and can explain the parts I have verified.”

## 60 seconds

“Imagine a support team trying to track laptop faults through chat messages. It is easy to lose the original request or forget which issues are urgent. ResolveDesk gives each request a number and connects it to one employee. The team can search, filter, edit and resolve issues, then review department counts and resolution times.

“The application runs locally. The frontend sends JSON to Java's built-in HTTP server. A service validates input and data access classes run prepared SQL through JDBC. MySQL enforces the employee relationship and keeps email addresses unique. A join gives the interface the current department without storing it twice. I can demonstrate how a status change affects both the individual record and an aggregate report. It is an AI-assisted portfolio project. Before shared deployment I would add authentication, permissions, audit records and HTTPS.”

## Two minutes

“An IT team needs to answer three questions quickly. What is broken, who needs help and which problems need immediate attention? ResolveDesk puts those answers in one local workspace. The overview summarizes the queue. The ticket page supports combined filters, pagination and search. Selecting an employee shows the issues associated with them. The reporting page can export a date range for review.

“Here is the main execution path. When someone submits a ticket, JavaScript reads the form and sends a POST request. Java checks the request body, parses JSON with Gson and validates the required fields. The data access object binds values to an INSERT. MySQL checks the employee reference and generates the ticket ID. Java then reads the joined record and returns it to the browser. The browser waits for a successful response before closing the form.

“One design decision is how to handle resolution time. Changing status to Resolved sets a timestamp. Editing notes later keeps that original timestamp. Reopening the issue clears it so unresolved work does not distort the average. The limitation is that we cannot reconstruct every previous resolution. I would add a separate events table if audit history became a requirement.

“The project includes tests that send real HTTP requests and check what comes back from MySQL. There are also Chrome captures for desktop and mobile layouts. An example of a bug caught during verification involved Enter selecting a search result and then also activating the next focused control. Preventing the default action fixed that interaction.

“I used AI assistance in developing this project. I can show the code I have studied, describe the checks I have repeated and explain changes I made myself. The current scope is one local demo workspace. I would need access controls, secure transport and operational monitoring before using it with real employee data.”

## A five-minute demonstration

Open Overview and compare a metric with its filtered queue. Create a Network ticket, search for its ID, edit its status and show the resolution timestamp. Filter Reports to today and export CSV. Reopen the ticket. End with the JOIN in TicketDAO and the AVG in ReportDAO. Use only fictional data.

## Architecture, database and Java questions

1. **Why this project?** It turns a common workplace problem into a small application that demonstrates forms, HTTP, SQL relationships and measurable outcomes.
2. **Why Java 21?** Its standard library provides HttpServer, JDBC interfaces and an HTTP test client. The project also uses List.getFirst from Java 21.
3. **Why MySQL?** One employee can own many tickets. Foreign keys, joins and aggregate queries fit that relationship.
4. **Why JDBC?** It exposes the SQL, parameter binding and resource lifetime directly. That makes each database operation easy to trace.
5. **Where does execution start?** The JVM enters Main.main. It opens a loopback listener, registers the handler and starts an eight-thread executor.
6. **What is a REST-style resource?** A named entity or collection accessed over HTTP. /api/tickets is a collection. /api/tickets/1001 is one resource.
7. **What do the methods mean?** GET reads, POST creates, PUT replaces editable fields and DELETE removes.
8. **What is JSON?** A text representation of objects, arrays and primitive values. Gson parses requests and serializes Java responses.
9. **How does the browser receive a result?** The api helper awaits fetch, checks the status, parses JSON when present and passes the result to a rendering function.
10. **What is a class versus an object?** Ticket declares the structure and behavior. Each row mapped by TicketDAO.read produces a separate Ticket object.
11. **What does a constructor do?** It initializes an object. Ticket can start empty or with the ID from a query result.
12. **Where is encapsulation?** Employee and Ticket keep fields private and expose access methods. TicketService handles input rules.
13. **Does the app rely on inheritance?** There is no business model hierarchy. Problem extends RuntimeException for request errors. Most classes collaborate by calling methods.
14. **What is a DAO?** A data access object contains persistence operations. TicketDAO uses a Connection provided by Main.
15. **What is a DBMS?** Software that stores, queries and enforces rules on data. MySQL is the relational DBMS used here.
16. **What is a primary key?** A unique, non-null identifier. A ticket number comes from the auto-increment ticket_id.
17. **What is a foreign key?** A constraint that requires the employee ID on a ticket to exist in employees.
18. **Why use a separate unique email constraint?** Employees have stable numeric IDs and email must also be unique. The constraint catches simultaneous duplicate attempts.
19. **What normalization decision did you make?** Employee name, email and department live on one employee row. Tickets reference that row by ID.
20. **What is the tradeoff of that decision?** A transfer changes the department shown for earlier tickets. A historical report would need department history or a snapshot.
21. **How does the ticket JOIN work?** It matches e.employee_id to t.employee_id and selects the employee fields along with t.*.
22. **Why LEFT JOIN for the directory?** It preserves employees with no issues. COUNT(t.ticket_id) ignores the resulting null ticket ID.
23. **What is CRUD?** Create, read, update and delete. Tickets support all four. Employee deletion is outside this project's scope.
24. **How does Java connect?** DBConnection.open reads the environment and DriverManager asks Connector/J to establish the MySQL connection.
25. **Why use try-with-resources?** It closes connections, statements and result sets even after a failure.
26. **What is SQL injection?** It occurs when input changes the meaning of a query. Prepared statements keep values separate from SQL text.
27. **How do you secure sorting?** TicketFilter maps four allowed sort keys to fixed expressions and rejects unknown keys.
28. **How does search work?** LOCATE matches a substring in title, employee name or the RD-prefixed ID. Search terms are bound parameters.
29. **How do filters interact?** A parenthesized OR group handles search. The other chosen conditions are combined with AND.
30. **Why count before applying status?** The other tabs need correct counts under the same search, department and priority selections.
31. **How does pagination work?** The offset is (page minus one) times size. LIMIT caps the result. Ticket ID breaks ties between equal timestamps.
32. **Which indexes help?** The employee key supports joining, the date indexes support range queries and the status/priority index supports queue queries. Substring scans can still be costly.
33. **How do you validate input?** The browser flags missing or invalid values. Java checks types, lengths, whitespace and allowed choices. MySQL enforces structural constraints.
34. **How are errors handled?** Main.handle translates expected exceptions to HTTP codes and safe messages. The UI keeps the form values on failure.
35. **Why use 201 and 204?** A create returns a new resource with 201. Successful deletion has no response body and uses 204.
36. **What happens when a ticket is resolved twice?** The UPDATE uses COALESCE, preserving the first timestamp while the ticket stays resolved.
37. **Why reset resolved_at on reopening?** The record is active again and should no longer contribute a completed duration.
38. **How is the average computed?** TIMESTAMPDIFF calculates elapsed seconds. AVG skips nulls. The screen converts seconds to hours and minutes.
39. **Which dates are included?** Reports select creation times from the start of the first day up to, but excluding, the day after the last day.
40. **How is the CSV protected?** Quote every value, double inner quotes and prefix formula-like cells with an apostrophe. Test commas, quotes and newlines together.
41. **How is browser text handled?** The esc helper encodes special HTML characters in dynamic templates. Plain messages use textContent. A same-origin content policy adds another boundary.
42. **What if the database stops?** The HTTP server can still serve static files. API calls return a safe error and the UI offers a retry.
43. **How would you debug a wrong total?** Reproduce the filters, inspect the Network response and run the same WHERE clause in MySQL. Compare the rows before investigating display code.
44. **How was it tested?** ApiChecks sends real requests against a separate seeded schema. Chrome exercises workflows. Screenshots exposed clipped tabs and inconsistent mobile alignment.
45. **What if two people edit at once?** The last update wins. A version field checked in WHERE could detect stale edits and return a conflict.
46. **What are the security limitations?** There is no sign-in, role enforcement, audit trail or HTTPS. Loopback binding limits network exposure but other local users may still act.
47. **What would you improve first?** For a shared office, identity and permissions. For historical analytics, an append-only ticket events table.
48. **How can you prove persistence?** Create a test record, restart only the Java process and fetch the same ID. The row remains in MySQL.

## Practice exercises

| Task | Expected result |
|---|---|
| Add Printing to TicketService.CATEGORIES, the category list in app.js and the schema check in a fresh practice DB. | A new printing issue saves, filters and appears in the category report. |
| Change the title limit to 100 in ticketForm and TicketService.validate. Add an API assertion for 101 characters. | The browser limits entry and Java rejects an oversized direct request. |
| Run `SELECT ticket_id, title FROM tickets WHERE priority='Critical' AND status <> 'Resolved';` | Every result is an unresolved critical ticket. Compare with Needs attention filtered to Critical. |
| Add an unresolved count using total minus resolved in the dashboard response. | The fresh sample returns 22. |
| Add a private boolean urgent and access methods to Ticket. Compute it from status and priority in TicketDAO.read. | GET includes the derived flag without another SQL column. |
| Trace ticket creation with a breakpoint at Main.api and TicketDAO.save. | Show the original body, validated object, insert, generated ID and HTTP 201. |

## Ownership

Keep a short log of changes you made, the files involved, a failed experiment and the test that proved your fix. Say which scaffolding, design, code and tests AI helped produce. Distinguish checks you ran yourself from the supplied results. If asked about an unfamiliar method, open it and reason through the inputs, query and outputs. Do not claim independent authorship of generated work.
