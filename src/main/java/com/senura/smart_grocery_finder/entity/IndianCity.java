package com.senura.smart_grocery_finder.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "indian_cities", uniqueConstraints = {
        @UniqueConstraint(name = "uk_state_city", columnNames = {"state_id", "name"})
})
public class IndianCity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "state_id", nullable = false)
    private IndianState state;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "default_pincode", nullable = false, length = 10)
    private String defaultPincode;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    public IndianCity(IndianState state, String name, String defaultPincode, double latitude, double longitude) {
        this.state = state;
        this.name = name;
        this.defaultPincode = defaultPincode;
        this.latitude = latitude;
        this.longitude = longitude;
    }
}
