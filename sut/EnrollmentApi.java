// =====================================================================
//  Campus Enrollment API  (System Under Test for our SoapUI demo)
//  Run with:   java EnrollmentApi.java        (needs JDK 11 or newer)
//  Listens on: http://localhost:8080
//  No Maven, no Spring, no libraries. Only the JDK.
// =====================================================================

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class EnrollmentApi {

    // ---------- Business constants (the "rules" from our spec) ----------
    static final int MIN_CREDITS = 3; // R3
    static final int MAX_CREDITS = 21; // R3
    static final int PROBATION_MAX = 12; // R4
    static final double PROBATION_GPA = 2.00; // R4
    static final int OVERLOAD_FROM = 19; // R5
    static final double OVERLOAD_MIN_GPA = 3.00; // R5
    static final int PRICE_PER_CREDIT = 1500; // R7 (EGP)
    static final double MERIT_GPA = 3.50; // R8
    static final int MERIT_PERCENT = 20; // R8

    // ---------- In-memory "database" ----------
    static final Map<Integer, Map<String, Object>> DB = new ConcurrentHashMap<>();
    static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/health", EnrollmentApi::handleHealth);
        server.createContext("/api/enrollments", EnrollmentApi::handleEnrollments);
        server.start();
        System.out.println("Campus Enrollment API is running on http://localhost:" + port);
        System.out.println("Press Ctrl+C to stop.");
    }

    // ---------- GET /health ----------
    static void handleHealth(HttpExchange ex) throws IOException {
        send(ex, 200, "{\"status\":\"UP\"}");
    }

    // ---------- Router for /api/enrollments and /api/enrollments/{id} ----------
    static void handleEnrollments(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        String idPart = path.replaceFirst("^/api/enrollments/?", "");

        try {
            if (idPart.isEmpty()) {
                if (method.equals("POST")) {
                    createEnrollment(ex);
                    return;
                }
                if (method.equals("GET")) {
                    listEnrollments(ex);
                    return;
                }
            } else {
                int id;
                try {
                    id = Integer.parseInt(idPart);
                } catch (NumberFormatException e) {
                    send(ex, 404, error("NOT_FOUND", "id", "Enrollment id must be a number"));
                    return;
                }
                if (method.equals("GET")) {
                    getEnrollment(ex, id);
                    return;
                }
                if (method.equals("DELETE")) {
                    cancelEnrollment(ex, id);
                    return;
                }
            }
            send(ex, 405, error("ERROR", "method", "Method " + method + " is not allowed here"));
        } catch (Exception e) {
            send(ex, 500, error("ERROR", "server", "Unexpected error: " + e.getMessage()));
        }
    }

    // ---------- POST /api/enrollments ----------
    static void createEnrollment(HttpExchange ex) throws IOException {
        Map<String, Object> body;
        try {
            body = MiniJson.parseObject(readBody(ex));
        } catch (IllegalArgumentException e) {
            send(ex, 400, error("ERROR", "body", "Body must be a JSON object: " + e.getMessage()));
            return;
        }

        // ---- Validation rules (400 Bad Request) ----
        Object studentId = body.get("studentId");
        if (!(studentId instanceof String) || !((String) studentId).matches("\\d{8}")) {
            send(ex, 400, error("ERROR", "studentId", "studentId must be exactly 8 digits")); // R1
            return;
        }
        Object semester = body.get("semester");
        if (!(semester instanceof String) || ((String) semester).trim().isEmpty()) {
            send(ex, 400, error("ERROR", "semester", "semester is required"));
            return;
        }
        Object gpaObj = body.get("gpa");
        if (!(gpaObj instanceof Double) || (Double) gpaObj < 0.0 || (Double) gpaObj > 4.0) {
            send(ex, 400, error("ERROR", "gpa", "gpa must be a number from 0.00 to 4.00")); // R2
            return;
        }
        double gpa = (Double) gpaObj;
        Object creditsObj = body.get("creditHours");
        if (!(creditsObj instanceof Double) || (Double) creditsObj % 1 != 0
                || (Double) creditsObj < MIN_CREDITS || (Double) creditsObj > MAX_CREDITS) {
            send(ex, 400, error("ERROR", "creditHours", "creditHours must be a whole number from 3 to 21")); // R3
            return;
        }
        int credits = ((Double) creditsObj).intValue();

        // ---- Business rules (422 Unprocessable Entity) ----
        // R4: a student on probation (GPA below 2.00) may take at most 12 credit hours
        if (gpa < PROBATION_GPA && credits > PROBATION_MAX) {
            send(ex, 422, rejected("R4", "Students on probation (GPA below 2.00) may take at most 12 credit hours"));
            return;
        }
        // R5: an overload (19 to 21 credit hours) needs a GPA of 3.00 or higher
        if (credits >= OVERLOAD_FROM && gpa <= OVERLOAD_MIN_GPA) {
            send(ex, 422, rejected("R5", "Overload (19 to 21 credit hours) requires a GPA of 3.00 or higher"));
            return;
        }

        // ---- R6: only one enrollment per student per semester (409 Conflict) ----
        for (Map<String, Object> e : DB.values()) {
            if (e.get("studentId").equals(studentId) && e.get("semester").equals(semester)) {
                send(ex, 409, error("CONFLICT", "semester", "Student is already enrolled in " + semester));
                return;
            }
        }

        // ---- R7 + R8: tuition calculation ----
        int baseTuition = credits * PRICE_PER_CREDIT;
        int meritDiscount = gpa >= MERIT_GPA ? baseTuition * MERIT_PERCENT / 100 : 0;
        int totalTuition = baseTuition - meritDiscount;

        // ---- Save and return 201 Created ----
        int id = NEXT_ID.getAndIncrement();
        Map<String, Object> enrollment = new LinkedHashMap<>();
        enrollment.put("id", id);
        enrollment.put("status", "APPROVED");
        enrollment.put("studentId", studentId);
        enrollment.put("semester", semester);
        enrollment.put("gpa", gpa);
        enrollment.put("creditHours", credits);
        enrollment.put("baseTuition", baseTuition);
        enrollment.put("meritDiscount", meritDiscount);
        enrollment.put("totalTuition", totalTuition);
        DB.put(id, enrollment);
        send(ex, 201, MiniJson.write(enrollment));
    }

    // ---------- GET /api/enrollments/{id} ----------
    static void getEnrollment(HttpExchange ex, int id) throws IOException {
        Map<String, Object> e = DB.get(id);
        if (e == null) {
            send(ex, 404, error("NOT_FOUND", "id", "No enrollment with id " + id));
            return;
        }
        send(ex, 200, MiniJson.write(e));
    }

    // ---------- GET /api/enrollments?studentId=12345678 ----------
    static void listEnrollments(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getQuery();
        String wanted = (query != null && query.startsWith("studentId=")) ? query.substring(10) : null;
        List<String> items = new ArrayList<>();
        for (Map<String, Object> e : DB.values()) {
            if (wanted == null || e.get("studentId").equals(wanted))
                items.add(MiniJson.write(e));
        }
        send(ex, 200, "{\"count\":" + items.size() + ",\"items\":[" + String.join(",", items) + "]}");
    }

    // ---------- DELETE /api/enrollments/{id} ----------
    static void cancelEnrollment(HttpExchange ex, int id) throws IOException {
        if (DB.remove(id) == null) {
            send(ex, 404, error("NOT_FOUND", "id", "No enrollment with id " + id));
            return;
        }
        send(ex, 200, "{\"id\":" + id + ",\"status\":\"CANCELLED\"}");
    }

    // ---------- Small helpers ----------
    static String rejected(String rule, String reason) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "REJECTED");
        m.put("rule", rule);
        m.put("reason", reason);
        return MiniJson.write(m);
    }

    static String error(String status, String field, String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", status);
        m.put("field", field);
        m.put("error", message);
        return MiniJson.write(m);
    }

    static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static void send(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
        System.out.println(ex.getRequestMethod() + " " + ex.getRequestURI() + "  ->  " + status);
    }

    // =================================================================
    // MiniJson: a tiny JSON reader/writer for flat objects only.
    // Numbers are read as Double, strings as String, true/false as Boolean.
    // =================================================================
    static class MiniJson {
        private final String s;
        private int i = 0;

        private MiniJson(String s) {
            this.s = s;
        }

        static Map<String, Object> parseObject(String text) {
            MiniJson p = new MiniJson(text == null ? "" : text.trim());
            Map<String, Object> result = p.readObject();
            p.skipSpaces();
            if (p.i != p.s.length())
                throw new IllegalArgumentException("unexpected text after the object");
            return result;
        }

        private Map<String, Object> readObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            expect('{');
            skipSpaces();
            if (peek() == '}') {
                i++;
                return map;
            }
            while (true) {
                skipSpaces();
                String key = readString();
                skipSpaces();
                expect(':');
                skipSpaces();
                map.put(key, readValue());
                skipSpaces();
                char c = next();
                if (c == '}')
                    return map;
                if (c != ',')
                    throw new IllegalArgumentException("expected , or } at position " + (i - 1));
            }
        }

        private Object readValue() {
            char c = peek();
            if (c == '"')
                return readString();
            if (s.startsWith("true", i)) {
                i += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", i)) {
                i += 5;
                return Boolean.FALSE;
            }
            if (s.startsWith("null", i)) {
                i += 4;
                return null;
            }
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0)
                i++;
            if (start == i)
                throw new IllegalArgumentException("unsupported value at position " + start);
            try {
                return Double.parseDouble(s.substring(start, i));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("bad number at position " + start);
            }
        }

        private String readString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = next();
                if (c == '"')
                    return sb.toString();
                if (c == '\\')
                    c = next();
                sb.append(c);
            }
        }

        private void skipSpaces() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i)))
                i++;
        }

        private char peek() {
            if (i >= s.length())
                throw new IllegalArgumentException("unexpected end of input");
            return s.charAt(i);
        }

        private char next() {
            char c = peek();
            i++;
            return c;
        }

        private void expect(char c) {
            if (next() != c)
                throw new IllegalArgumentException("expected '" + c + "' at position " + (i - 1));
        }

        static String write(Map<String, Object> map) {
            StringBuilder sb = new StringBuilder("{");
            for (Map.Entry<String, Object> e : map.entrySet()) {
                if (sb.length() > 1)
                    sb.append(',');
                sb.append('"').append(e.getKey()).append("\":");
                Object v = e.getValue();
                if (v instanceof String)
                    sb.append('"').append(((String) v).replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
                else
                    sb.append(v);
            }
            return sb.append('}').toString();
        }
    }
}
