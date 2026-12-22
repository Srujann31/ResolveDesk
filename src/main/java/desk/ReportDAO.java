package desk;

import java.sql.*;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

public class ReportDAO {
    private final Connection db;
    private final LocalDate from, until;
    private static final String RANGE = " WHERE created_at >= ? AND created_at < ? ";

    public ReportDAO(Connection db, Map<String,String> query) {
        this.db = db;
        try {
            from = LocalDate.parse(query.getOrDefault("from","1000-01-01"));
            LocalDate to = LocalDate.parse(query.getOrDefault("to","9999-12-30"));
            if (from.getYear() < 1000 || to.getYear() > 9999 || from.isAfter(to) || to.equals(LocalDate.of(9999,12,31)))
                throw new Problem(400,"Choose a valid date range.");
            until = to.plusDays(1);
        } catch (DateTimeParseException e) {
            throw new Problem(400,"Use dates in YYYY-MM-DD format.");
        }
    }

    private void dates(PreparedStatement ps) throws SQLException {
        ps.setString(1,from.toString());
        ps.setString(2,until.toString());
    }

    private Map<String,Integer> breakdown(String column) throws SQLException {
        Map<String,Integer> counts = new LinkedHashMap<>();
        // Only internal column names are passed here.
        String source = column.equals("department") ? TicketDAO.JOIN : " FROM tickets ";
        String sql = "SELECT " + column + ", COUNT(*)" + source + RANGE
                + "GROUP BY " + column + " ORDER BY 2 DESC, 1";
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            dates(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) counts.put(rs.getString(1),rs.getInt(2));
            }
        }
        return counts;
    }

    public Map<String,Object> summary(boolean dashboard) throws SQLException {
        Map<String,Object> result = new LinkedHashMap<>();
        String sql = """
            SELECT COUNT(*), COUNT(resolved_at), AVG(TIMESTAMPDIFF(SECOND, created_at, resolved_at)),
                   CURDATE() FROM tickets
            """ + RANGE;
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            dates(ps);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                result.put("total",rs.getInt(1));
                result.put("resolved",rs.getInt(2));
                result.put("averageSeconds",rs.getObject(3));
                result.put("today",rs.getString(4));
            }
        }
        result.put("status",breakdown("status"));
        result.put("priority",breakdown("priority"));
        if (dashboard) {
            result.put("activity",activity());
            TicketDAO tickets = new TicketDAO(db);
            result.put("recent",tickets.list(Map.of("size","6")));
            result.put("urgent",tickets.list(Map.of("size","6","urgent","true","sort","priority")));
        } else {
            result.put("category",breakdown("category"));
            result.put("department",breakdown("department"));
        }
        return result;
    }

    private List<Object> activity() throws SQLException {
        String sql = """
            SELECT day, SUM(opened), SUM(working), SUM(done), SUM(finished)
            FROM (
                SELECT DATE(created_at) AS day, status='Open' AS opened,
                       status='In Progress' AS working, status='Resolved' AS done, 0 AS finished
                FROM tickets WHERE created_at >= CURDATE() - INTERVAL 6 DAY
                UNION ALL
                SELECT DATE(resolved_at), 0, 0, 0, 1
                FROM tickets WHERE resolved_at >= CURDATE() - INTERVAL 6 DAY
            ) AS events GROUP BY day ORDER BY day
            """;
        List<Object> rows = new ArrayList<>();
        try (PreparedStatement ps = db.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(Map.of("day",rs.getString(1),"Open",rs.getInt(2),"In Progress",rs.getInt(3),
                    "Resolved",rs.getInt(4),"finished",rs.getInt(5)));
            }
        }
        return rows;
    }

    static String cell(String text) {
        if (text == null) return "\"\"";
        String trimmed = text.stripLeading();
        if ((!trimmed.isEmpty() && "=+-@＝＋－＠".indexOf(trimmed.charAt(0)) >= 0)
                || text.startsWith("\t") || text.startsWith("\r") || text.startsWith("\n"))
            text = "'" + text;
        return "\"" + text.replace("\"","\"\"") + "\"";
    }

    public String csv() throws SQLException {
        StringBuilder out = new StringBuilder("ID,Title,Employee,Email,Department,Category,Priority,Status,Created,Updated,Resolved,Description,Resolution notes\r\n");
        String sql = """
            SELECT ticket_id,title,name,email,department,category,priority,status,
                   created_at,updated_at,resolved_at,description,resolution_notes
            """ + TicketDAO.JOIN + RANGE + "ORDER BY ticket_id DESC";
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            dates(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StringJoiner row = new StringJoiner(",");
                    for (int i = 1; i <= 13; i++) row.add(cell(rs.getString(i)));
                    out.append(row).append("\r\n");
                }
            }
        }
        return out.toString();
    }
}
