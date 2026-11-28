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
}
