package desk;

import java.sql.*;

public class DBConnection {
    public static Connection open() throws SQLException {
        String url = System.getenv().getOrDefault("DB_URL",
            "jdbc:mysql://127.0.0.1:3306/resolvedesk?connectTimeout=2500&socketTimeout=6000");
        String password = System.getenv("DB_PASSWORD");
        if (password == null || password.isBlank()) throw new SQLException("Missing DB_PASSWORD");
        return DriverManager.getConnection(url, System.getenv().getOrDefault("DB_USER", "desk"), password);
    }
}
