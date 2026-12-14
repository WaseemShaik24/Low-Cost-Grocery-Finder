package com.senura.smart_grocery_finder.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "supported_platforms")
public class SupportedPlatform {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "requires_pincode", nullable = false)
    private boolean requiresPincode = false;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "last_success_at")
    private LocalDateTime lastSuccessAt;

    @Column(name = "last_error", length = 255)
    private String lastError;

    @Column(name = "total_requests", nullable = false)
    private long totalRequests = 0;

    @Column(name = "failed_requests", nullable = false)
    private long failedRequests = 0;

    public SupportedPlatform(String code, String displayName, boolean requiresPincode) {
        this.code = code;
        this.displayName = displayName;
        this.requiresPincode = requiresPincode;
        this.active = true;
    }
}
