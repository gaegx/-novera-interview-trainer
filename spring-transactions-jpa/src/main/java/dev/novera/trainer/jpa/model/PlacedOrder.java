package dev.novera.trainer.jpa.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "placed_order")
public class PlacedOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String sku;
    private long amount;

    public PlacedOrder() {
    }

    public PlacedOrder(String sku, long amount) {
        this.sku = sku;
        this.amount = amount;
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public long getAmount() {
        return amount;
    }
}
