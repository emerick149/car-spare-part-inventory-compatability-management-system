package com.carspares.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "spare_parts", uniqueConstraints = @UniqueConstraint(columnNames = "sku"))
public class SparePart {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String sku;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(nullable = false, length = 80)
    private String brand;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private int reorderLevel;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(length = 40)
    private String shelfLocation;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected SparePart() {
    }

    public SparePart(String sku, String name, String category, String brand, int quantity,
                     int reorderLevel, BigDecimal unitPrice, String shelfLocation, String description) {
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.brand = brand;
        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
        this.unitPrice = unitPrice;
        this.shelfLocation = shelfLocation;
        this.description = description;
    }

    @PrePersist
    void setCreatedAt() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getBrand() { return brand; }
    public int getQuantity() { return quantity; }
    public int getReorderLevel() { return reorderLevel; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public String getShelfLocation() { return shelfLocation; }
    public String getDescription() { return description; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void removeStock(int amount) {
        if (amount < 0 || amount > quantity) {
            throw new IllegalArgumentException("The requested quantity is not available.");
        }
        quantity -= amount;
    }

    public void restoreStock(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("The quantity to restore cannot be negative.");
        }
        quantity += amount;
    }

    public void update(String sku, String name, String category, String brand, int quantity,
                       int reorderLevel, BigDecimal unitPrice, String shelfLocation, String description) {
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.brand = brand;
        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
        this.unitPrice = unitPrice;
        this.shelfLocation = shelfLocation;
        this.description = description;
    }
}
