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
@Table(name = "api_sync_logs")
public class ApiSyncLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "platform_code", nullable = false, length = 40)
    private String platformCode;

    @Column(name = "query_text", length = 200)
    private String queryText;

    @Column(length = 10)
    private String pincode;

    @Column(nullable = false, length = 40)
    private String status;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "result_count", nullable = false)
    private int resultCount = 0;

    @Column(name = "credits_remaining", length = 40)
    private String creditsRemaining;

    @Column(name = "error_message", length = 255)
    private String errorMessage;

    @Column(name = "checked_at", nullable = false)
    private LocalDateTime checkedAt = LocalDateTime.now();
}
