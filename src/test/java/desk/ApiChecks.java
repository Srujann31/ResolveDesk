package desk;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.util.UUID;

/** Run explicitly against a disposable, seeded database. Creates one employee per run. */
public class ApiChecks {
    static final HttpClient CLIENT = HttpClient.newHttpClient();
    static final String BASE = "http://127.0.0.1:8081/api/";
    static int checks;

    static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks++;
    }

    static String request(String path, String method, String data, int expected) throws Exception {
        var req = HttpRequest.newBuilder(URI.create(BASE + path))
            .header("Content-Type", "application/json")
            .method(method, HttpRequest.BodyPublishers.ofString(data)).build();
        var response = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        check(response.statusCode() == expected, path + " expected " + expected + ", received " + response.statusCode());
        return response.body();
    }

    static JsonObject get(String path) throws Exception {
        return JsonParser.parseString(request(path,"GET","",200)).getAsJsonObject();
    }

    static JsonObject save(String path, JsonObject data) throws Exception {
        boolean update = path.contains("/");
        String body = request(path,update ? "PUT" : "POST",data.toString(),update ? 200 : 201);
        return JsonParser.parseString(body).getAsJsonObject();
    }

    static int count(JsonObject data, String key) { return data.get(key).getAsInt(); }

    public static void main(String[] args) throws Exception {
        if (!"yes".equals(System.getenv("DESK_TEST_DB"))) throw new IllegalStateException("See docs/TESTING.md");
        var all = get("tickets?size=100");
        var dashboard = get("dashboard");
        check(count(all,"total")==50 && count(dashboard,"total")==50, "fixture size");
        check(count(dashboard,"resolved")==28 && count(dashboard.getAsJsonObject("status"),"Open")==14, "status");
        check(count(dashboard.getAsJsonObject("urgent"),"total")==9,"attention");
        check(count(get("tickets?q=RD-1050"),"total")==1,"ID");
        check(count(get("tickets?q=VPN"),"total")==3,"title");
        check(count(get("tickets?q=Maya%20Chen"),"total")==4,"name");
        check(count(get("tickets?priority=High&department=Finance&category=Network&status=Open&q=Wi-Fi"),"total")==1,"combined");
        var page = get("tickets?sort=oldest&size=5&page=2").getAsJsonArray("items");
        check(page.size()==5 && count(page.get(0).getAsJsonObject(),"ticketId")==1006,"sort and offset");
        request("tickets?sort=invalid","GET","",400);
        request("tickets/0","GET","",400);
        request("tickets/abc","GET","",400);
        request("tickets/999999","GET","",404);
        request("tickets","POST","{",400);
        request("tickets","POST","x".repeat(66000),413);
        var reports = get("reports");
        long seconds = 0;
        for (var element : all.getAsJsonArray("items")) {
            var t = element.getAsJsonObject();
            if (!t.get("resolvedAt").isJsonNull()) {
                var created = java.sql.Timestamp.valueOf(t.get("createdAt").getAsString());
                var resolved = java.sql.Timestamp.valueOf(t.get("resolvedAt").getAsString());
                seconds += (resolved.getTime() - created.getTime()) / 1000;
            }
        }
        check(Math.abs(reports.get("averageSeconds").getAsDouble()-seconds/28.0)<.01,"mean");
        for (String key : new String[]{"department","category","priority","status"}) {
            var counts = reports.getAsJsonObject(key);
            check(counts.asMap().values().stream().mapToInt(JsonElement::getAsInt).sum()==50,key);
        }
        var empty = get("reports?to=2000-01-01");
        check(count(empty,"total")==0 && empty.get("averageSeconds").isJsonNull(),"empty range");
        request("reports?to=2025-01-01&from=2026-01-01","GET","",400);
        String today = dashboard.get("today").getAsString();
        String range = "?from=" + today + "&to=" + today;
        int before = count(get("reports"+range),"total");
        JsonObject e = new JsonObject();
        e.addProperty("name","Test Analyst");
        e.addProperty("department","Finance");
        e.addProperty("email","qa-" + UUID.randomUUID() + "@example.com");
        int eid = count(save("employees",e),"employeeId");
        request("employees","POST",e.toString(),409);
        e.addProperty("email","qa-" + UUID.randomUUID() + "@example.com");
        int twin = count(save("employees",e),"employeeId");
        var namesakes = JsonParser.parseString(request("employees?q=Test%20Analyst","GET","",200)).getAsJsonArray();
        int previousId = 0;
        boolean foundFirst = false, foundTwin = false, ordered = true;
        for (var item : namesakes) {
            var employee = item.getAsJsonObject();
            if (!employee.get("name").getAsString().equals("Test Analyst")) continue;
            int currentId = count(employee,"employeeId");
            ordered &= currentId > previousId;
            previousId = currentId;
            foundFirst |= currentId == eid;
            foundTwin |= currentId == twin;
        }
        check(foundFirst && foundTwin && ordered,"same-name employees returned in ID order");
        e.addProperty("department","Sales");
        e.addProperty("email",get("employees/"+eid).get("email").getAsString());
        save("employees/"+eid,e);
        check(get("employees/"+eid).get("department").getAsString().equals("Sales"),"edit employee");
        e.addProperty("email","broken");
        request("employees","POST",e.toString(),400);

        var data = new JsonObject();
        data.addProperty("employeeId",eid);
        data.addProperty("title","=2+2");
        data.addProperty("description","Cable, \"blue\"\nSecond line");
        data.addProperty("priority","High");
        data.addProperty("category","Hardware");
        for (String key : new String[]{"title","description","category","priority","employeeId"}) {
            var invalid = data.deepCopy();
            invalid.addProperty(key,"  ");
            request("tickets","POST",invalid.toString(),400);
        }
        for (String key : new String[]{"priority","category","title","employeeId"}) {
            var invalid = data.deepCopy();
            invalid.addProperty(key,key.equals("employeeId")?"999999":key.equals("title")?"a".repeat(141):"unknown");
            request("tickets","POST",invalid.toString(),400);
        }
        var ticket = save("tickets",data);
        String path = "tickets/"+count(ticket,"ticketId");
        check(ticket.get("status").getAsString().equals("Open") && ticket.get("department").getAsString().equals("Sales"),"defaults and join");
        check(count(get("employees/"+eid),"ticketCount")==1,"employee count");
        check(count(get("reports"+range),"total")==before+1,"inclusive dates");
        String csv = request("reports.csv"+range,"GET","",200);
        check(csv.contains("\"'=2+2\"") && csv.contains("\"Cable, \"\"blue\"\"\nSecond line\""),"CSV");
        data.addProperty("title","Revised");
        data.addProperty("priority","Critical");
        data.addProperty("status","In Progress");
        save(path,data);
        var edited = get(path);
        check(edited.get("priority").getAsString().equals("Critical") && edited.get("title").getAsString().equals("Revised")
              && edited.get("status").getAsString().equals("In Progress"),"edit");
        data.addProperty("status","Resolved");
        data.addProperty("resolutionNotes","Replaced cable");
        var stamp = save(path,data).get("resolvedAt");
        check(!stamp.isJsonNull(),"resolve");
        Thread.sleep(1100);
        check(save(path,data).get("resolvedAt").equals(stamp),"retain resolution");
        data.addProperty("status","Open");
        check(save(path,data).get("resolvedAt").isJsonNull(),"reopen");
        request(path,"DELETE","",204);
        request(path,"GET","",404);
        check(count(get("employees/"+eid),"ticketCount")==0,"employee with no tickets");
        System.out.println(checks+" checks passed");
    }
}
