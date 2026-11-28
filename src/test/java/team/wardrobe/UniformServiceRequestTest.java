package team.wardrobe;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import team.wardrobe.employee.model.Department;
import team.wardrobe.employee.model.Employee;
import team.wardrobe.uniform.model.UniformType;
import team.wardrobe.uniform.service.model.UniformServiceRequest;
import team.wardrobe.uniform.service.model.UniformServiceRequest.Action;
import team.wardrobe.uniform.service.model.UniformServiceRequest.Status;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class UniformServiceRequestTest {
    @Autowired
    private EntityManager database;

    @Test
    void tracksRepairFromDropOffThroughCompletion() {
        var department = new Department("Maintenance");
        var employee = new Employee("00042", "Test", "Employee", department);
        var pants = new UniformType("Work pants");
        database.persist(department);
        database.persist(employee);
        database.persist(pants);

        var date = LocalDate.of(2026, 11, 28);
        var request = new UniformServiceRequest(employee, pants, date, "Torn seam", Action.REPAIR);
        database.persist(request);
        database.flush();
        database.clear();

        var saved = database.find(UniformServiceRequest.class, request.getId());
        assertEquals(Status.OPEN, saved.getStatus());
        assertEquals("00042", saved.getEmployee().getEid());
        assertEquals(pants.getId(), saved.getUniformType().getId());
        assertEquals(date, saved.getDroppedOffOn());
        assertEquals("Torn seam", saved.getIssue());
        assertEquals(Action.REPAIR, saved.getRequestedAction());
        saved.complete();
        database.flush();
        database.clear();

        assertEquals(Status.COMPLETED, database.find(UniformServiceRequest.class, request.getId()).getStatus());
    }
}
