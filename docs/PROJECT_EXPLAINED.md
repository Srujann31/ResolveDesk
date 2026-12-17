# ResolveDesk from the first click

Think of a helpdesk receiving ten messages about broken laptops. A message can disappear in a chat thread. A ticket has an ID, a requester, an issue, urgency and a state. You can find it later and record what worked.

## Three parts of one application

The **frontend** is what runs inside the browser. Open `src/main/resources/static/index.html` to find the sidebar, header and empty main workspace. `style.css` controls size, color and layout. `app.js` responds to clicks and builds the current view. Search for `navigate`, `refresh` and `ticketPage` in that order.

The **backend** is a Java program. Open `src/main/java/desk/Main.java`. The JVM starts at `main`, which creates a local HttpServer. It waits for requests even after the first page is visible. Its `handle` method sends a browser file or calls `api`.

The **database** is MySQL. It keeps information on disk after the Java process stops. The schema defines what a row means. Sample records are separate in `database/seed.sql`. The Java app never runs this file automatically.

## Learn HTTP by watching one request

Open the browser developer tools, choose Network, then select All Tickets. Look for `/api/tickets`. An HTTP request contains a method, a path and sometimes a body. The API is the agreement about the paths, accepted inputs and returned shapes. JSON is the text format used to carry the data. Quoted keys identify values, braces enclose an object and brackets enclose an array.

```json
{"employeeId":1,"title":"Monitor flickers","description":"Only on HDMI","category":"Hardware","priority":"Medium"}
```

| CRUD operation | HTTP request | Database work |
|---|---|---|
| Create | POST /api/tickets with the JSON above | INSERT and get a generated key |
| Read | GET /api/tickets/1001 | SELECT the ticket and employee |
| Update | PUT /api/tickets/1001 with all editable fields and status | UPDATE the matching row |
| Delete | DELETE /api/tickets/1001 after confirmation | DELETE the matching row |

CRUD means create, read, update and delete. The example paths assume sample IDs. Use a temporary ticket for destructive experiments.

## Read one Java class

A class describes how to build and use an object. `Ticket.java` describes the fields a ticket can hold. An object is one instance in memory. Compare these two lines from `TicketService.validate` and `TicketDAO.read`.

```java
Ticket ticket = new Ticket();
Ticket t = new Ticket(rs.getInt("ticket_id"));
```

The constructor is the code invoked after `new`. The first constructor starts without a database ID. The second starts with the ID read from the current result row. A setter like `ticket.setTitle(...)` writes a private field. A getter like `t.getTitle()` reads it. Encapsulation keeps direct field access inside the model. The setters are simple. Validation lives in the service, so a setter alone does not guarantee valid data.

An Employee object represents a person. It carries `ticketCount` for display. This number comes from a query and is never stored on the employee row. Ticket objects also carry display fields like the employee name. Compare `Ticket.java` with the tickets table to see this distinction.

## Make sense of the SQL

A **primary key** uniquely identifies a row. MySQL assigns `ticket_id` automatically. A **foreign key** points at another table's primary key. `tickets.employee_id` must point at an existing employee. One person can have many tickets. That relationship prevents a ticket from silently pointing to a missing person.

Try this shortened version of the join in `TicketDAO.SELECT`.

```sql
SELECT t.ticket_id, t.title, e.name, e.department
FROM tickets t JOIN employees e ON e.employee_id = t.employee_id
WHERE t.status = 'Open'
ORDER BY t.created_at DESC;
```

The letters t and e are short names for tables. JOIN combines matching rows for this result. Changing a department updates what the next join returns for all that employee's tickets. That is why you do not need to change many copies of a department. `EmployeeDAO.search` starts at employees and uses LEFT JOIN so people without requests remain visible. Counting `t.ticket_id` skips the empty match.

## How Java talks to MySQL

JDBC is the standard Java interface for databases. Connector/J translates those operations for MySQL. `DBConnection.open` reads the connection URL, account and password from the process environment. `DriverManager.getConnection` gives back a Connection.

A DAO, or data access object, keeps database work together. `TicketDAO` has methods for tickets and `EmployeeDAO` for employees. Keeping SQL here lets you change how a row is retrieved without rewriting button handling or input rules.

A PreparedStatement separates SQL structure from data. In `TicketDAO.get` the query ends with `WHERE ticket_id=?`. `ps.setInt(1,id)` supplies the first placeholder. During insertion, `ps.setString(2,t.getTitle())` safely supplies the title. Even a title containing a quote remains data. This prevents user text from becoming executable SQL. Sort syntax cannot be supplied as a value, so `TicketFilter` selects from fixed SQL fragments instead.

`executeQuery` returns a ResultSet. Each `rs.next()` moves to another row. `executeUpdate` runs a write. Try-with-resources closes statements, result sets and connections even if an exception interrupts the method.

## Trace a new ticket, end to end

1. Click New ticket. The delegated click handler in `app.js` finds `data-act="new"` and calls `loadPanel`.
2. `api("employees")` uses fetch to request the directory. Java reads the employees from MySQL. `ticketForm` puts names and email addresses in the selector.
3. Select a person. The browser displays the person's department. Only their ID is needed when saving.
4. Enter a title and description, choose a category and priority and submit. `panel.onsubmit` reads FormData, checks required and invalid fields and disables the save button.
5. The `api` helper sends JSON to POST /api/tickets. The new ticket has no ID yet.
6. `Main.api` chooses the tickets branch. `body` checks type and size and Gson parses the object. `TicketService.validate` strips outer whitespace, checks allowed options and assigns Open for creation.
7. `TicketDAO.save` chooses INSERT because the ID argument is zero. It binds the employee ID, title, description, category and priority.
8. MySQL checks the employee reference, creates the ID, sets timestamps and uses the Open default. The database commits the insert.
9. `getGeneratedKeys` returns that new ID. `TicketDAO.get` joins back to employees and `read` constructs a Ticket.
10. Java serializes the object with Gson and returns HTTP 201. The frontend closes the panel, shows the real ID in a toast and calls `refresh` for the active view. Reopening Overview fetches fresh totals.
11. If a check fails, the form stays open and shows an error. Client checks help the person filling the form. Java also checks input because another program can send HTTP requests without using the form.

## Find and update a record

Try searching for VPN, then choose Network. `TicketFilter` adds a group of OR comparisons for title, employee and ID. It combines the search group with other conditions using AND. `LOCATE` searches for a literal substring. A short delay avoids a query per keystroke. `TicketDAO.list` groups rows by status before applying the current status tab. A second SELECT returns one page. Page 3 at size 10 skips 20 rows using OFFSET and reads at most 10 with LIMIT.

Edit the ticket and mark it Resolved. `TicketDAO.save` updates both the status and the time. `COALESCE(resolved_at,NOW())` keeps an existing timestamp when you only change the notes. Returning to Open or In Progress clears the timestamp. Notes remain editable after reopening.

## Verify the numbers yourself

`ReportDAO.summary` counts all matching rows, counts non-null resolution times and averages elapsed seconds. `breakdown` uses GROUP BY for department, category, status and priority. Check the unfiltered reports against this query.

```sql
SELECT COUNT(*) AS total, COUNT(resolved_at) AS resolved,
       AVG(TIMESTAMPDIFF(SECOND, created_at, resolved_at)) AS average_seconds
FROM tickets;
```

Two completed tickets taking 30 and 90 minutes average 60 minutes. An open ticket has a null duration, so it contributes nothing to either the sum or divisor. If none are resolved, AVG returns null and the screen shows a dash. An actual duration of zero is different.

`ReportDAO.activity` combines creation and resolution dates using UNION ALL. If you create one ticket on Monday and resolve it on Tuesday, it contributes to the blue line on Monday and the green line on Tuesday. These counts describe the records currently stored.

## When something fails

An exception is Java's way of interrupting a normal operation to report trouble. `Problem` carries expected errors like a missing title or unknown ID. `Main.handle` maps a duplicate email to 409 and a missing employee reference to 400. If MySQL is unavailable, JDBC throws SQLException. Java logs a state and numeric code, returns a general 500 message and keeps serving the interface. Check the server, database name, port and environment settings, then use Try again. There is no second hidden copy of your tickets in the browser.
