package team.wardrobe;

import jakarta.persistence.EntityManager;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.support.TransactionTemplate;
import team.wardrobe.employee.model.Department;
import team.wardrobe.employee.model.Employee;
import team.wardrobe.uniform.model.UniformType;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.security.user.name=counter", "spring.security.user.password=test-only"
})
class IntakeWorkflowTest {
    @LocalServerPort int port;
    @Autowired TransactionTemplate transactions;
    @Autowired EntityManager database;
    private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

    private HttpResponse<String> exchange(String path, String form) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Basic " + java.util.Base64.getEncoder().encodeToString(
                        "counter:test-only".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        if (form != null) {
            request.header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String match(String html, String pattern) {
        var matcher = Pattern.compile(pattern).matcher(html);
        assertTrue(matcher.find(), "Expected form element: " + pattern);
        return matcher.group(1);
    }

    private String csrf(String html) {
        return "&_csrf=" + match(html, "name=\"_csrf\"[^>]*value=\"([^\"]+)\"");
    }

    @Test
    void browserLoginAfterErrorOpensIntake() throws Exception {
        URI base = URI.create("http://localhost:" + port);
        var body = HttpResponse.BodyHandlers.ofString();
        client.send(HttpRequest.newBuilder(base.resolve("/error")).header("Accept", "text/html").build(), body);
        var login = client.send(HttpRequest.newBuilder(base.resolve("/login")).build(), body);
        var form = "username=counter&password=test-only" + csrf(login.body());
        var response = client.send(HttpRequest.newBuilder(base.resolve("/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), body);
        assertEquals(302, response.statusCode());
        URI destination = base.resolve(response.headers().firstValue("location").orElseThrow());
        assertEquals("/intake", destination.getPath());
        var intake = client.send(HttpRequest.newBuilder(destination).build(), body);
        assertEquals(200, intake.statusCode());
        assertTrue(intake.body().contains("Open requests"));
    }

    @Test
    void staffCanLookUpAnEmployeeRecordADropOffAndCompleteIt() throws Exception {
        Long itemId = transactions.execute(tx -> {
            var department = new Department("Test workshop");
            var item = new UniformType("Test work pants");
            database.persist(department);
            database.persist(new Employee("00107", "Alex", "Rivera", department));
            database.persist(item);
            return item.getId();
        });
        assertTrue(exchange("/intake?eid=unknown", null).body().contains("No employee found"));
        var lookup = exchange("/intake?eid=00107", null);
        assertEquals(200, lookup.statusCode());
        assertTrue(lookup.body().contains("Alex Rivera"));
        String form = "eid=00107&itemId=" + itemId + "&droppedOffOn=2026-11-28&action=REPAIR&issue=Torn+seam";
        assertEquals(302, exchange("/intake", form + csrf(lookup.body())).statusCode());
        var queue = exchange("/intake", null).body();
        assertTrue(queue.contains("Torn seam"));
        var completion = match(queue, "action=\"(/intake/[0-9]+/complete)\"");
        assertEquals(302, exchange(completion, csrf(queue).substring(1)).statusCode());
        assertFalse(exchange("/intake", null).body().contains("Torn seam"));
    }

    @Test
    void staffCanSetUpIssueReturnAndReceiveUniforms() throws Exception {
        String token = csrf(exchange("/staff", null).body());
        assertEquals(302, exchange("/staff/departments", "name=Electrical" + token).statusCode());
        assertEquals(302, exchange("/staff/types", "name=Service+shirt" + token).statusCode());
        String setup = exchange("/staff", null).body();
        String department = match(setup, "value=\"([0-9]+)\">Electrical</option>");
        String item = match(setup, "value=\"([0-9]+)\">Service shirt</option>");
        assertEquals(302, exchange("/staff/employees", "eid=00911&firstName=Lee&lastName=Park&departmentId=" + department + token).statusCode());
        assertEquals(302, exchange("/staff/allocations", "quantity=11&departmentId=" + department + "&itemId=" + item + token).statusCode());
        var profile = exchange("/staff?eid=00911", null).body();
        assertTrue(profile.contains("Electrical · Service shirt · 11"));
        var employee = match(profile, "name=\"employeeId\" value=\"([0-9]+)\"");
        assertEquals(302, exchange("/staff/issues", "quantity=2&size=M&issuedOn=2026-11-28&employeeId=" + employee + "&itemId=" + item + token).statusCode());
        var history = exchange("/staff?eid=00911", null).body();
        assertTrue(history.contains("2 × Service shirt · M"));
        String returnPath = match(history, "action=\"(/staff/issues/[0-9]+/return)\"");
        assertEquals(302, exchange(returnPath, "returnedOn=2026-11-29" + token).statusCode());
        assertTrue(exchange("/staff?eid=00911", null).body().contains("Returned 2026-11-29"));
        assertEquals(302, exchange("/staff/orders", "reference=C123&orderedOn=2026-11-28&size=M&quantity=7&itemId=" + item + token).statusCode());
        var orders = exchange("/staff/orders", null).body();
        var receipt = match(orders, "action=\"(/staff/orders/[0-9]+/receive)\"");
        assertEquals(302, exchange(receipt, "received=3" + token).statusCode());
        assertEquals(302, exchange(receipt, "received=3" + token).statusCode());
        assertEquals(400, exchange(receipt, "received=8" + token).statusCode());
        assertTrue(exchange("/staff/orders", null).body().contains("Received 3 · Outstanding 4"));
    }
}
