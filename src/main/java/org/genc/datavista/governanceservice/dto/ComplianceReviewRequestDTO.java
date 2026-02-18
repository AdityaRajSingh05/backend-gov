package org.genc.datavista.governanceservice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

/**
 * DTO for creating a new compliance review.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ComplianceReviewRequestDTO {

    @NotNull(message = "Dataset ID is required")
    private Long datasetId;

    private Boolean maskingApplied;

    private String retentionPeriod;

    private String encryptionPolicyStatus;

    private String retentionPolicyStatus;

    private String policyStatus;

    private String complianceStatus;
}
