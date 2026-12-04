package com.example.eshop.catalog.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name="inventory_adjustment_documents")
@Getter @Setter @NoArgsConstructor
public class InventoryAdjustment {
    @Id @Column(length=120) private String reference;
    @Column(nullable=false) private String actor;
    @Column(nullable=false,length=64) private String fingerprint;
    @Column(nullable=false,columnDefinition="text") private String document;
    @Column(nullable=false) private java.time.Instant createdAt;
}
