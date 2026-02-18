package org.genc.datavista.governanceservice.dto;

import lombok.*;

/**
 * DTO for updating an existing compliance review.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ComplianceReviewUpdateDTO {
    private Long datasetId;
    private Boolean maskingApplied;
    private String retentionPeriod;
    private String encryptionPolicyStatus;
    private String retentionPolicyStatus;
    private String policyStatus;
    private String complianceStatus;
}
