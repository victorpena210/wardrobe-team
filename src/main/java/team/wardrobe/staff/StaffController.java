package team.wardrobe.staff;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import team.wardrobe.employee.model.*;
import team.wardrobe.uniform.model.*;
import team.wardrobe.orders.CintasOrderLine;

@Controller
@RequestMapping("/staff")
@Transactional(readOnly = true)
public class StaffController {
    private final EntityManager db;

    public StaffController(EntityManager db) { this.db = db; }

    @GetMapping
    public String staff(Model model, @RequestParam(defaultValue = "") String eid) {
        model.addAttribute("departments", db.createQuery("from Department where active = true order by name", Department.class).getResultList());
        model.addAttribute("items", db.createQuery("from UniformType where active = true order by name", UniformType.class).getResultList());
        model.addAttribute("allocations", db.createQuery("""
                from DepartmentUniformAllocation a join fetch a.department join fetch a.uniformType
                order by a.department.name, a.uniformType.name
                """, DepartmentUniformAllocation.class).getResultList());
        model.addAttribute("today", LocalDate.now(ZoneId.of("America/Chicago")));
        model.addAttribute("eid", eid.strip());
        if (!eid.isBlank()) {
            var employee = db.createQuery("from Employee e join fetch e.department where e.eid = :eid", Employee.class)
                    .setParameter("eid", eid.strip()).getResultList().stream().findFirst().orElse(null);
            model.addAttribute("employee", employee);
            model.addAttribute("assignments", db.createQuery("""
                    from EmployeeUniformAssignment a join fetch a.uniformType where a.employee = :employee
                    order by a.issuedOn desc, a.id desc
                    """, EmployeeUniformAssignment.class).setParameter("employee", employee).getResultList());
        }
        return "staff";
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        model.addAttribute("today", LocalDate.now(ZoneId.of("America/Chicago")));
        model.addAttribute("items", db.createQuery("from UniformType where active = true order by name", UniformType.class).getResultList());
        model.addAttribute("lines", db.createQuery("""
                from CintasOrderLine l join fetch l.uniformType order by l.orderedOn desc, l.reference, l.id
                """, CintasOrderLine.class).getResultList());
        return "orders";
    }

    private String field(String value, int max) {
        String cleaned = value.strip();
        if (cleaned.isEmpty() || cleaned.length() > max) {
            throw new IllegalArgumentException("Enter a value between 1 and " + max + " characters.");
        }
        return cleaned;
    }

    private void positive(int quantity) {
        if (quantity < 1) throw new IllegalArgumentException("Quantity must be positive.");
    }

    private <T> T record(Class<T> type, long id) {
        T entity = db.find(type, id, LockModeType.PESSIMISTIC_WRITE);
        if (entity == null) throw new IllegalArgumentException("The selected record no longer exists.");
        return entity;
    }

    @PostMapping("/departments")
    @Transactional
    public String department(@RequestParam String name) {
        db.persist(new Department(field(name, 100)));
        return "redirect:/staff";
    }

    @PostMapping("/types")
    @Transactional
    public String uniformType(@RequestParam String name) {
        db.persist(new UniformType(field(name, 100)));
        return "redirect:/staff";
    }

    @PostMapping("/employees")
    @Transactional
    public String employee(@RequestParam String eid, @RequestParam String firstName, @RequestParam String lastName,
                           @RequestParam long departmentId, RedirectAttributes redirect) {
        var employee = new Employee(field(eid, 64), field(firstName, 100), field(lastName, 100), record(Department.class, departmentId));
        db.persist(employee);
        redirect.addAttribute("eid", employee.getEid());
        return "redirect:/staff";
    }

    @PostMapping("/allocations")
    @Transactional
    public String allocation(@RequestParam long departmentId, @RequestParam long itemId, @RequestParam int quantity) {
        var department = record(Department.class, departmentId);
        var item = record(UniformType.class, itemId);
        var existing = db.createQuery("from DepartmentUniformAllocation where department = :dept and uniformType = :item", DepartmentUniformAllocation.class)
                .setParameter("dept", department).setParameter("item", item).getResultList();
        if (quantity < 0) throw new IllegalArgumentException("Allowance cannot be negative.");
        if (quantity == 0) existing.forEach(db::remove);
        else if (existing.isEmpty()) db.persist(new DepartmentUniformAllocation(department, item, quantity));
        else existing.get(0).setQuantity(quantity);
        return "redirect:/staff";
    }

    @PostMapping("/issues")
    @Transactional
    public String issue(@RequestParam long employeeId, @RequestParam long itemId, @RequestParam String size,
                        @RequestParam int quantity, @RequestParam LocalDate issuedOn, RedirectAttributes redirect) {
        positive(quantity);
        var employee = record(Employee.class, employeeId);
        db.persist(new EmployeeUniformAssignment(employee, record(UniformType.class, itemId), field(size, 32), quantity, issuedOn));
        redirect.addAttribute("eid", employee.getEid());
        return "redirect:/staff";
    }

    @PostMapping("/issues/{id}/return")
    @Transactional
    public String returned(@PathVariable long id, @RequestParam LocalDate returnedOn, RedirectAttributes redirect) {
        var issued = record(EmployeeUniformAssignment.class, id);
        if (returnedOn.isBefore(issued.getIssuedOn())) throw new IllegalArgumentException("Return date precedes the issue date.");
        if (issued.getReturnedOn() == null) issued.setReturnedOn(returnedOn);
        redirect.addAttribute("eid", issued.getEmployee().getEid());
        return "redirect:/staff";
    }

    @PostMapping("/orders")
    @Transactional
    public String order(@RequestParam String reference, @RequestParam long itemId, @RequestParam String size,
                        @RequestParam LocalDate orderedOn, @RequestParam int quantity) {
        positive(quantity);
        db.persist(new CintasOrderLine(field(reference, 80), record(UniformType.class, itemId), field(size, 32), orderedOn, quantity));
        return "redirect:/staff/orders";
    }

    @PostMapping("/orders/{id}/receive")
    @Transactional
    public String receive(@PathVariable long id, @RequestParam int received) {
        record(CintasOrderLine.class, id).recordReceivedTotal(received);
        return "redirect:/staff/orders";
    }

    @ExceptionHandler({IllegalArgumentException.class, org.hibernate.exception.ConstraintViolationException.class,
                       org.springframework.dao.DataIntegrityViolationException.class})
    @ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
    public String invalid(Exception ex, Model model) {
        model.addAttribute("message", ex instanceof IllegalArgumentException ? ex.getMessage() : "A matching record already exists.");
        return "staff-error";
    }
}
