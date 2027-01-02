package desk;

import java.sql.*;
import java.util.*;

public class EmployeeDAO {
    private final Connection db;
    public EmployeeDAO(Connection db) { this.db = db; }

    public List<Employee> search(String term, String department, int id) throws SQLException {
        String sql = """
            SELECT e.*, COUNT(t.ticket_id) AS ticket_count
            FROM employees e LEFT JOIN tickets t ON e.employee_id = t.employee_id
            WHERE (? = 0 OR e.employee_id = ?)
              AND (? = '' OR e.department = ?)
              AND (LOCATE(?, e.name) OR LOCATE(?, e.email))
            GROUP BY e.employee_id ORDER BY e.name, e.employee_id
            """;
        List<Employee> employees = new ArrayList<>();
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setInt(1,id);
            ps.setInt(2,id);
            ps.setString(3,department);
            ps.setString(4,department);
            ps.setString(5,term);
            ps.setString(6,term);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Employee e = new Employee(rs.getInt("employee_id"));
                    e.setName(rs.getString("name"));
                    e.setEmail(rs.getString("email"));
                    e.setDepartment(rs.getString("department"));
                    e.setTicketCount(rs.getInt("ticket_count"));
                    employees.add(e);
                }
            }
        }
        return employees;
    }

    public Employee get(int id) throws SQLException {
        var result = search("", "", id);
        if (result.isEmpty()) throw new Problem(404,"Employee not found.");
        return result.getFirst();
    }

    public Employee save(Employee employee, int id) throws SQLException {
        String sql = id == 0 ? "INSERT INTO employees(name,email,department) VALUES(?,?,?)"
                             : "UPDATE employees SET name=?,email=?,department=? WHERE employee_id=?";
        try (PreparedStatement ps = db.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1,employee.getName());
            ps.setString(2,employee.getEmail());
            ps.setString(3,employee.getDepartment());
            if (id != 0) ps.setInt(4,id);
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
}
