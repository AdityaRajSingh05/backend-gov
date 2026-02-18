package org.genc.datavista.governanceservice.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * Response DTO for compliance review API.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ComplianceReviewResponseDTO {
    private Long id;
    private Long datasetId;
    private Boolean maskingApplied;
    private String retentionPeriod;
    private String encryptionPolicyStatus;
    private String retentionPolicyStatus;
    private String policyStatus;
    private String complianceStatus;
    private LocalDateTime lastReviewed;
}
