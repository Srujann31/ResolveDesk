package desk;

import com.google.gson.*;
import java.util.*;

public class TicketService {
    static final List<String> CATEGORIES = List.of("Hardware","Software","Network","Access and Login","Email","Other");
    static final List<String> PRIORITIES = List.of("Critical","High","Medium","Low");
    static final List<String> STATUSES = List.of("Open","In Progress","Resolved");
    static final List<String> DEPARTMENTS = List.of("Engineering","Human Resources","Finance","Operations","Sales");

    private static boolean isBlank(String text) {
        // Java's isWhitespace excludes nonbreaking spaces found in pasted text.
        return text.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c));
    }

    static String required(JsonObject body, String key, int max) {
        JsonElement value = body.get(key);
        if (!(value instanceof JsonPrimitive p) || !p.isString() || isBlank(p.getAsString()))
            throw new Problem(key, "This field is required.");
        String text = p.getAsString().strip();
        if (text.length() > max || text.indexOf(0) >= 0)
            throw new Problem(key, "Use up to " + max + " valid characters.");
        return text;
    }

    static String choice(String key, String value, List<String> values) {
        if (!values.contains(value)) throw new Problem(key, "Choose a valid option.");
        return value;
    }

    static Ticket validate(JsonObject data, boolean creating) {
        Ticket ticket = new Ticket();
        JsonElement id = data.get("employeeId");
        if (!(id instanceof JsonPrimitive p) || !p.getAsString().matches("[1-9][0-9]{0,8}"))
            throw new Problem("employeeId", "Select an employee.");
        ticket.setEmployeeId(p.getAsInt());
        ticket.setTitle(required(data,"title",140));
        ticket.setDescription(required(data,"description",4000));
        ticket.setCategory(choice("category", required(data,"category",32), CATEGORIES));
        ticket.setPriority(choice("priority", required(data,"priority",16), PRIORITIES));
        ticket.setStatus(creating ? "Open" : choice("status", required(data,"status",16), STATUSES));
        if (!creating && data.has("resolutionNotes") && !data.get("resolutionNotes").isJsonNull()) {
            JsonElement notes = data.get("resolutionNotes");
            if (!(notes instanceof JsonPrimitive n) || !n.isString())
                throw new Problem("resolutionNotes", "Enter text.");
            if (!isBlank(n.getAsString())) ticket.setResolutionNotes(required(data,"resolutionNotes",4000));
        }
        return ticket;
    }

    static Employee employee(JsonObject data) {
        Employee employee = new Employee();
        String name = required(data,"name",90);
        if (!name.matches("[\\p{L}\\p{M} .’'-]+") || name.codePoints().noneMatch(Character::isLetter))
            throw new Problem("name","Use a name with letters.");
        employee.setName(name);
        String email = required(data,"email",180);
        if (!email.matches("[^\\s@]+@[^\\s@.]+(\\.[^\\s@.]+)+"))
            throw new Problem("email","Enter a valid email address.");
        employee.setEmail(email);
        employee.setDepartment(choice("department", required(data,"department",40), DEPARTMENTS));
        return employee;
    }
}
