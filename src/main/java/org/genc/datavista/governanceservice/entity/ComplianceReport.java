package org.genc.datavista.governanceservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "compliance_report")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class ComplianceReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dataset_name", nullable = false)
    private String datasetName;

    @Column(name = "retention_period", length = 50)
    private String retentionPeriod;

    @Column(name = "is_encrypted")
    private Boolean isEncrypted;

    @Column(name = "policy_status", length = 50)
    @Builder.Default
    private String policyStatus = "UNDER_REVIEW";

    @Column(name = "last_reviewed_at")
    private LocalDateTime lastReviewedAt;

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
