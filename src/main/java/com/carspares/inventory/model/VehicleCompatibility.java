package com.carspares.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "vehicle_compatibility")
public class VehicleCompatibility {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "part_id", nullable = false)
    private SparePart part;

    @Column(nullable = false, length = 60)
    private String make;

    @Column(nullable = false, length = 80)
    private String model;

    @Column(nullable = false)
    private int yearFrom;

    @Column(nullable = false)
    private int yearTo;

    @Column(length = 80)
    private String engine;

    protected VehicleCompatibility() {
    }

    public VehicleCompatibility(SparePart part, String make, String model, int yearFrom,
                                int yearTo, String engine) {
        this.part = part;
        this.make = make;
        this.model = model;
        this.yearFrom = yearFrom;
        this.yearTo = yearTo;
        this.engine = engine;
    }

    public Long getId() { return id; }
    public SparePart getPart() { return part; }
    public String getMake() { return make; }
    public String getModel() { return model; }
    public int getYearFrom() { return yearFrom; }
    public int getYearTo() { return yearTo; }
    public String getEngine() { return engine; }
}
