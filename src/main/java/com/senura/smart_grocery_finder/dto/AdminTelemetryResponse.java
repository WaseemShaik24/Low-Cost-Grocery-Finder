package com.senura.smart_grocery_finder.dto;

import com.senura.smart_grocery_finder.entity.ApiSyncLog;
import com.senura.smart_grocery_finder.entity.LocationCache;
import com.senura.smart_grocery_finder.entity.SupportedPlatform;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminTelemetryResponse {
    private long supportedStatesCount;
    private long supportedCitiesCount;
    private long cachedLocationCount;
    private long livePriceHistoryCount;
    private long demoStorePriceCount;
    private long totalApiCalls;
    private long failedApiCalls;
    private LocalDateTime lastSuccessfulSync;
    private String lastCreditsRemaining;
    private boolean apiKeyConfigured;
    private List<SupportedPlatform> platforms;
    private List<ApiSyncLog> recentLogs;
    private List<LocationCache> cachedLocations;
    private List<PincodeCoverageDto> pincodeCoverage;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PincodeCoverageDto {
        private String pincode;
        private long totalChecks;
        private long successfulPlatforms;
        private LocalDateTime lastCheckedAt;
    }
}
