package desk;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Executors;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Main {
    private static final Gson JSON = new GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create();
    private static final int MAX_BYTES = 65536;
    private static final Map<String,String> MIME = Map.of(
        "html","text/html", "js","text/javascript", "css","text/css",
        "svg","image/svg+xml", "woff2","font/woff2");

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT","8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", Main::handle);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("ResolveDesk http://127.0.0.1:" + port);
    }

    private static void handle(HttpExchange x) throws IOException {
        try (x) {
            x.getResponseHeaders().set("X-Content-Type-Options","nosniff");
            x.getResponseHeaders().set("Cache-Control","no-store");
            x.getResponseHeaders().set("Content-Security-Policy",
                    "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; frame-ancestors 'none'; base-uri 'none'");
            try {
                String host = x.getRequestHeaders().getFirst("Host");
                String origin = x.getRequestHeaders().getFirst("Origin");
                if (host == null || !host.matches("(127\\.0\\.0\\.1|localhost)(:[0-9]+)?")
                        || (origin != null && !origin.equals("http://" + host)))
                    throw new Problem(403,"Use the local application URL.");
                String path = x.getRequestURI().getPath();
                if (path.startsWith("/api/")) api(x,path);
                else asset(x,path);
            } catch (Problem p) {
                json(x,p.status,Map.of("error",p.getMessage(),"field",p.field));
            } catch (JsonParseException | IllegalArgumentException e) {
                json(x,400,Map.of("error","Invalid request. Check the data and try again."));
            } catch (SQLException e) {
                System.err.println("MySQL state " + e.getSQLState() + ", code " + e.getErrorCode());
                if (e.getErrorCode() == 1062)
                    json(x,409,Map.of("error","This email is already in use.","field","email"));
                else if (e.getErrorCode() == 1452)
                    json(x,400,Map.of("error","Choose an existing employee.","field","employeeId"));
                else json(x,500,Map.of("error","Cannot access MySQL. Check the server, database setup and connection settings."));
            } catch (RuntimeException e) {
                System.err.println(e.getClass().getSimpleName());
                json(x,500,Map.of("error","Unexpected server error. Try again."));
            }
        }
    }

    private static void asset(HttpExchange x, String path) throws IOException {
        if (!x.getRequestMethod().equals("GET")) throw new Problem(405,"Use GET.");
        if (path.equals("/")) path = "/index.html";
        String type = MIME.get(path.substring(path.lastIndexOf('.')+1));
        if (type == null || !path.matches("/[a-zA-Z0-9_.-]+")) throw missing();
        try (InputStream in = Main.class.getResourceAsStream("/static" + path)) {
            if (in == null) throw missing();
            send(x,200,type,in.readAllBytes());
        }
    }

    private static Map<String,String> query(URI uri) {
        Map<String,String> params = new HashMap<>();
        String raw = uri.getRawQuery();
        if (raw != null) {
            if (raw.length() > 4000) throw new Problem(400,"Search is too long.");
            for (String pair : raw.split("&")) {
                String[] kv = pair.split("=",2);
                if (kv.length == 2 && !kv[1].isBlank())
                    params.put(URLDecoder.decode(kv[0],UTF_8),URLDecoder.decode(kv[1],UTF_8));
            }
        }
        return params;
    }

    private static JsonObject body(HttpExchange x) throws IOException {
        String type = x.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.split(";")[0].equalsIgnoreCase("application/json"))
            throw new Problem(400,"Send a JSON object.");
        byte[] bytes = x.getRequestBody().readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) throw new Problem(413,"Request is too large.");
        JsonObject data = JSON.fromJson(new String(bytes,UTF_8),JsonObject.class);
        if (data == null) throw new Problem(400,"Missing JSON object.");
        return data;
    }

    private static void api(HttpExchange x, String path) throws SQLException, IOException {
        String[] parts = path.substring(5).split("/",-1);
        if (parts.length > 2) throw missing();
        int id = parts.length == 2 ? Problem.positive(parts[1]) : 0;
        String method = x.getRequestMethod();
        Map<String,String> params = query(x.getRequestURI());
        Object result;
        try (Connection db = DBConnection.open()) {
            switch (parts[0]) {
                case "tickets" -> {
                    TicketDAO dao = new TicketDAO(db);
                    if (method.equals("GET")) result = id == 0 ? dao.list(params) : dao.get(id);
                    else if (id > 0 && method.equals("DELETE")) {
                        dao.delete(id);
                        x.sendResponseHeaders(204,-1);
                        return;
                    } else if (method.equals(id == 0 ? "POST" : "PUT"))
                        result = dao.save(TicketService.validate(body(x),id == 0),id);
                    else throw unsupported();
                }
                case "employees" -> {
                    EmployeeDAO dao = new EmployeeDAO(db);
                    if (method.equals("GET")) {
                        String department = params.getOrDefault("department","");
                        if (id == 0 && !department.isEmpty())
                            TicketService.choice("department",department,TicketService.DEPARTMENTS);
                        result = id == 0 ? dao.search(params.getOrDefault("q",""),department,0) : dao.get(id);
                    }
                    else if (method.equals(id == 0 ? "POST" : "PUT"))
                        result = dao.save(TicketService.employee(body(x)),id);
                    else throw unsupported();
                }
                case "dashboard","reports","reports.csv" -> {
                    if (id != 0) throw missing();
                    if (!method.equals("GET")) throw unsupported();
                    boolean dashboard = parts[0].equals("dashboard");
                    ReportDAO report = new ReportDAO(db,dashboard ? Map.of() : params);
                    if (parts[0].equals("reports.csv")) {
                        x.getResponseHeaders().set("Content-Disposition","attachment; filename=resolvedesk.csv");
                        send(x,200,"text/csv",report.csv().getBytes(UTF_8));
                        return;
                    }
                    result = report.summary(dashboard);
                }
                default -> throw missing();
            }
        }
        json(x,method.equals("POST") ? 201 : 200,result);
    }

    private static Problem unsupported() { return new Problem(405,"Method not supported."); }
    private static Problem missing() { return new Problem(404,"Resource not found."); }

    private static void json(HttpExchange x, int code, Object value) throws IOException {
        send(x,code,"application/json",JSON.toJson(value).getBytes(UTF_8));
    }

    private static void send(HttpExchange x, int code, String type, byte[] bytes) throws IOException {
        x.getResponseHeaders().set("Content-Type",type + (type.startsWith("text/") ? "; charset=utf-8" : ""));
        x.sendResponseHeaders(code,bytes.length);
        x.getResponseBody().write(bytes);
    }
}
