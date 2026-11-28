package team.wardrobe.uniform.service.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import team.wardrobe.employee.model.Employee;
import team.wardrobe.shared.model.WardrobeRecord;
import team.wardrobe.uniform.model.UniformType;

@Entity
@Table(name = "uniform_service_requests")
public class UniformServiceRequest extends WardrobeRecord {
    public enum Action {
        REPAIR("Repair"), SIZE_CHANGE("Size change"), CLEANING("Cleaning"), RETURN("Return");

        private final String label;

        Action(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum Status {
        OPEN, COMPLETED
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uniform_type_id", nullable = false)
    private UniformType uniformType;

    @Column(nullable = false)
    private LocalDate droppedOffOn;

    @NotBlank
    @Size(max = 1000)
    @Column(nullable = false, length = 1000)
    private String issue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Action requestedAction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.OPEN;

    protected UniformServiceRequest() {
    }

    public UniformServiceRequest(Employee employee, UniformType uniformType, LocalDate droppedOffOn,
                                String issue, Action requestedAction) {
        this.employee = employee;
        this.uniformType = uniformType;
        this.droppedOffOn = droppedOffOn;
        this.issue = issue;
        this.requestedAction = requestedAction;
    }

    public Employee getEmployee() {
        return employee;
    }

    public UniformType getUniformType() {
        return uniformType;
    }

    public LocalDate getDroppedOffOn() {
        return droppedOffOn;
    }

    public String getIssue() {
        return issue;
    }

    public Action getRequestedAction() {
        return requestedAction;
    }

    public Status getStatus() {
        return status;
    }

    public void complete() {
        status = Status.COMPLETED;
    }
}
