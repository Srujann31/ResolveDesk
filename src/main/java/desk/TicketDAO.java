package desk;

import java.sql.*;
import java.util.*;

public class TicketDAO {
    private final Connection db;
    static final String JOIN = " FROM tickets t JOIN employees e ON e.employee_id=t.employee_id ";
    static final String SELECT = "SELECT t.*, name, email, department" + JOIN;

    public TicketDAO(Connection db) { this.db = db; }

    private Ticket read(ResultSet rs) throws SQLException {
        Ticket t = new Ticket(rs.getInt("ticket_id"));
        t.setEmployeeId(rs.getInt("employee_id"));
        t.setName(rs.getString("name"));
        t.setEmail(rs.getString("email"));
        t.setDepartment(rs.getString("department"));
        t.setTitle(rs.getString("title"));
        t.setDescription(rs.getString("description"));
        t.setCategory(rs.getString("category"));
        t.setPriority(rs.getString("priority"));
        t.setStatus(rs.getString("status"));
        t.setCreatedAt(rs.getString("created_at"));
        t.setUpdatedAt(rs.getString("updated_at"));
        t.setResolvedAt(rs.getString("resolved_at"));
        t.setResolutionNotes(rs.getString("resolution_notes"));
        return t;
    }

    public Ticket get(int id) throws SQLException {
        try (PreparedStatement ps = db.prepareStatement(SELECT + "WHERE ticket_id=?")) {
            ps.setInt(1,id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new Problem(404,"Ticket not found.");
                return read(rs);
            }
        }
    }

    public Map<String,Object> list(Map<String,String> query) throws SQLException {
        TicketFilter filter = new TicketFilter(query);
        Map<String,Integer> counts = new HashMap<>();
        String sql = "SELECT status, COUNT(*)" + JOIN + filter.where() + " GROUP BY status";
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            filter.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) counts.put(rs.getString(1),rs.getInt(2));
            }
        }
        int all = counts.values().stream().mapToInt(Integer::intValue).sum();
        counts.put("All",all);
        int total = filter.status.isEmpty() ? all : counts.getOrDefault(filter.status,0);
        filter.applyStatus();
        long offset = (long)(filter.page - 1) * filter.size;
        String pageSql = SELECT + filter.where() + " ORDER BY " + filter.order
                + " LIMIT ? OFFSET ?";
        List<Ticket> items = new ArrayList<>();
        try (PreparedStatement ps = db.prepareStatement(pageSql)) {
            int next = filter.bind(ps);
            ps.setInt(next, filter.size);
            ps.setLong(next + 1, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) items.add(read(rs));
            }
        }
        return Map.of("items",items,"total",total,"counts",counts,"page",filter.page,"size",filter.size);
    }

    public Ticket save(Ticket t, int id) throws SQLException {
        // COALESCE keeps the original time on edits while a ticket stays resolved.
        String sql = id == 0 ? """
            INSERT INTO tickets(employee_id,title,description,category,priority)
            VALUES(?,?,?,?,?)
            """ : """
            UPDATE tickets SET employee_id=?, title=?, description=?, category=?, priority=?,
                status=?, resolution_notes=?, updated_at=NOW(),
                resolved_at=CASE WHEN ?='Resolved' THEN COALESCE(resolved_at,NOW()) ELSE NULL END
            WHERE ticket_id=?
            """;
        try (PreparedStatement ps = db.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1,t.getEmployeeId());
            ps.setString(2,t.getTitle());
            ps.setString(3,t.getDescription());
            ps.setString(4,t.getCategory());
            ps.setString(5,t.getPriority());
            if (id != 0) {
                ps.setString(6,t.getStatus());
                ps.setString(7,t.getResolutionNotes());
                ps.setString(8,t.getStatus());
                ps.setInt(9,id);
            }
            ps.executeUpdate();
            if (id == 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    id = keys.getInt(1);
                }
            }
        }
        return get(id);
    }

    public void delete(int id) throws SQLException {
        try (PreparedStatement ps = db.prepareStatement("DELETE FROM tickets WHERE ticket_id=?")) {
            ps.setInt(1,id);
            if (ps.executeUpdate() == 0) throw new Problem(404,"Ticket not found.");
        }
    }
}
