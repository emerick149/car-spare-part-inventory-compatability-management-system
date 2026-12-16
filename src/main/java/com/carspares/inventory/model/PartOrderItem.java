package com.carspares.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "part_order_items")
public class PartOrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private PartOrder order;

    @ManyToOne(optional = false)
    @JoinColumn(name = "part_id", nullable = false)
    private SparePart part;

    @Column(nullable = false, length = 120)
    private String partName;

    @Column(nullable = false, length = 40)
    private String sku;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    protected PartOrderItem() {
    }

    public PartOrderItem(SparePart part, int quantity) {
        this.part = part;
        this.partName = part.getName();
        this.sku = part.getSku();
        this.quantity = quantity;
        this.unitPrice = part.getUnitPrice();
    }

    void setOrder(PartOrder order) {
        this.order = order;
    }

    public Long getId() { return id; }
    public SparePart getPart() { return part; }
    public String getPartName() { return partName; }
    public String getSku() { return sku; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
}
