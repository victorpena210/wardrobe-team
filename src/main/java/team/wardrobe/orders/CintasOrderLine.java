package team.wardrobe.orders;

import java.time.LocalDate;
import jakarta.persistence.*;
import team.wardrobe.shared.model.WardrobeRecord;
import team.wardrobe.uniform.model.UniformType;

@Entity
@Table(name = "cintas_order_lines", uniqueConstraints = @UniqueConstraint(columnNames = {"order_reference", "uniform_type_id", "size"}))
public class CintasOrderLine extends WardrobeRecord {
    @Column(name = "order_reference", nullable = false, length = 80)
    private String reference;

    @ManyToOne(optional = false)
    @JoinColumn(name = "uniform_type_id")
    private UniformType uniformType;

    @Column(nullable = false, length = 32)
    private String size;
    @Column(nullable = false)
    private LocalDate orderedOn;
    @Column(nullable = false)
    private int ordered;
    @Column(nullable = false)
    private int received;

    protected CintasOrderLine() {}

    public CintasOrderLine(String reference, UniformType uniformType, String size, LocalDate orderedOn, int ordered) {
        this.reference = reference;
        this.uniformType = uniformType;
        this.size = size;
        this.orderedOn = orderedOn;
        this.ordered = ordered;
    }

    public String getReference() { return reference; }
    public UniformType getUniformType() { return uniformType; }
    public String getSize() { return size; }
    public LocalDate getOrderedOn() { return orderedOn; }
    public int getOrdered() { return ordered; }
    public int getReceived() { return received; }
    public int getOutstanding() { return ordered - received; }

    public void recordReceivedTotal(int total) {
        if (total < received || total > ordered) {
            throw new IllegalArgumentException("Received total must be between the previous total and the quantity ordered.");
        }
        received = total;
    }
}
