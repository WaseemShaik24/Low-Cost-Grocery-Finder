package com.senura.smart_grocery_finder.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "price_history")
public class PriceHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Item product;

    @Column(name = "source_type", nullable = false, length = 30)
    private String sourceType;

    @Column(nullable = false, length = 80)
    private String platform;

    @Column(name = "external_product_id", length = 150)
    private String externalProductId;

    @Column(name = "external_product_name", length = 255)
    private String externalProductName;

    @Column(length = 100)
    private String brand;

    @Column(name = "package_size", length = 60)
    private String packageSize;

    @Column(length = 100)
    private String locality;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(name = "state_name", length = 100)
    private String stateName;

    @Column(name = "city_name", length = 100)
    private String cityName;

    @Column(name = "product_url", length = 600)
    private String productUrl;

    @Column(length = 60)
    private String eta;

    @Column(length = 120)
    private String variant;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(precision = 10, scale = 2)
    private BigDecimal mrp;

    @Column(name = "in_stock", nullable = false)
    private boolean inStock = true;

    @Column(name = "observed_at", nullable = false)
    private LocalDateTime observedAt = LocalDateTime.now();
}
