package desk;

import java.sql.*;
import java.util.*;

class TicketFilter {
    private final List<String> conditions = new ArrayList<>();
    private final List<Object> values = new ArrayList<>();
    final String order;
    final String status;
    final int page, size;

    TicketFilter(Map<String,String> query) {
        page = Problem.positive(query.getOrDefault("page","1"));
        size = Problem.positive(query.getOrDefault("size","10"));
        if (size > 100) throw new Problem(400,"Maximum page size is 100.");
        order = switch (query.getOrDefault("sort","newest")) {
            case "newest" -> "created_at DESC, ticket_id DESC";
            case "oldest" -> "created_at, ticket_id";
            case "priority" -> "FIELD(priority,'Critical','High','Medium','Low'), created_at DESC, ticket_id DESC";
            case "updated" -> "updated_at DESC, ticket_id DESC";
            default -> throw new Problem(400,"Unknown sort option.");
        };
        status = query.getOrDefault("status","");
        if (!status.isEmpty()) TicketService.choice("status",status,TicketService.STATUSES);
        addChoice(query,"department",TicketService.DEPARTMENTS);
        addChoice(query,"category",TicketService.CATEGORIES);
        addChoice(query,"priority",TicketService.PRIORITIES);
        if (query.containsKey("employeeId")) {
            conditions.add("t.employee_id = ?");
            values.add(Problem.positive(query.get("employeeId")));
        }
        String term = query.getOrDefault("q","").strip();
        if (!term.isEmpty()) {
            conditions.add("(LOCATE(?, title) OR LOCATE(?, name) OR LOCATE(?, CONCAT('RD-', ticket_id)))");
            values.add(term);
            values.add(term);
            // An empty search string would match every ID in MySQL's LOCATE.
            values.add(term.startsWith("#") && term.length() > 1 ? term.substring(1) : term);
        }
        if ("true".equals(query.get("urgent")))
            conditions.add("status <> 'Resolved' AND priority IN ('Critical','High')");
    }

    private void addChoice(Map<String,String> query, String column, List<String> allowed) {
        String value = query.getOrDefault(column,"");
        if (!value.isEmpty()) {
            conditions.add(column + " = ?");
            values.add(TicketService.choice(column, value, allowed));
        }
    }

    // Count tabs before applying the selected status.
    void applyStatus() {
        if (!status.isEmpty()) {
            conditions.add("status = ?");
            values.add(status);
        }
    }

    String where() {
        return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ",conditions);
    }

    int bind(PreparedStatement ps) throws SQLException {
        int i = 1;
        for (Object value : values) ps.setObject(i++,value);
        return i;
    }
}
