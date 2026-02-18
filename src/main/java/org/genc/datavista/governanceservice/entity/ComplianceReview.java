package org.genc.datavista.governanceservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity representing a compliance review for a dataset.
 */
@Entity
@Table(name = "compliance_reviews")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ComplianceReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dataset_id", nullable = false)
    private Long datasetId;

    @Column(name = "masking_applied")
    private Boolean maskingApplied;

    @Column(name = "retention_period")

    private String retentionPeriod;

    @Column(name = "encryption_policy_status")
    private String encryptionPolicyStatus;

    @Column(name = "retention_policy_status")
    private String retentionPolicyStatus;

    @Column(name = "policy_status", nullable = false)
    private String policyStatus;

    @Column(name = "compliance_status", nullable = false)
    private String complianceStatus;

    @Column(name = "last_reviewed", nullable = false)
    private LocalDateTime lastReviewed;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (lastReviewed == null) {
            lastReviewed = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
