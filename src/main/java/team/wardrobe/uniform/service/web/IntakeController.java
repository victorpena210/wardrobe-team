package team.wardrobe.uniform.service.web;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import team.wardrobe.employee.model.Employee;
import team.wardrobe.uniform.model.UniformType;
import team.wardrobe.uniform.service.model.UniformServiceRequest;
import team.wardrobe.uniform.service.model.UniformServiceRequest.Action;
import team.wardrobe.uniform.service.model.UniformServiceRequest.Status;

@Controller
@Transactional(readOnly = true)
public class IntakeController {
    private final EntityManager database;

    public IntakeController(EntityManager database) {
        this.database = database;
    }

    private Employee findEmployee(String eid) {
        return database.createQuery("select e from Employee e join fetch e.department where e.eid = :eid", Employee.class)
                .setParameter("eid", eid.strip()).getResultStream().findFirst().orElse(null);
    }

    @GetMapping({"/", "/intake"})
    public String intake(@RequestParam(required = false) String eid, Model model) {
        if (eid != null) {
            model.addAttribute("eid", eid.strip());
            model.addAttribute("employee", findEmployee(eid));
            model.addAttribute("items", database.createQuery(
                    "from UniformType where active = true order by name", UniformType.class).getResultList());
            model.addAttribute("actions", Action.values());
            model.addAttribute("today", LocalDate.now(ZoneId.of("America/Chicago")));
        }
        model.addAttribute("requests", database.createQuery("""
                select r from UniformServiceRequest r join fetch r.employee join fetch r.uniformType
                where r.status = :status order by r.droppedOffOn, r.id
                """, UniformServiceRequest.class).setParameter("status", Status.OPEN).getResultList());
        return "intake";
    }

    @PostMapping("/intake")
    @Transactional
    public String record(@RequestParam String eid, @RequestParam Long itemId, @RequestParam LocalDate droppedOffOn,
                         @RequestParam Action action, @RequestParam String issue, RedirectAttributes redirect) {
        Employee employee = findEmployee(eid);
        UniformType item = database.find(UniformType.class, itemId);
        if (employee == null || item == null || !item.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a current employee record and uniform type.");
        }
        if (issue.isBlank() || issue.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter an issue of up to 1000 characters.");
        }
        database.persist(new UniformServiceRequest(employee, item, droppedOffOn, issue.strip(), action));
        redirect.addFlashAttribute("notice", "Drop-off recorded.");
        return "redirect:/intake";
    }

    @PostMapping("/intake/{id}/complete")
    @Transactional
    public String complete(@PathVariable Long id, RedirectAttributes redirect) {
        UniformServiceRequest request = database.find(UniformServiceRequest.class, id);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        request.complete();
        redirect.addFlashAttribute("notice", "Request completed.");
        return "redirect:/intake";
    }
}
