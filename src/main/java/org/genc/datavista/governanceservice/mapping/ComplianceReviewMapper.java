package org.genc.datavista.governanceservice.mapping;

import org.genc.datavista.governanceservice.dto.ComplianceReviewRequestDTO;
import org.genc.datavista.governanceservice.dto.ComplianceReviewResponseDTO;
import org.genc.datavista.governanceservice.entity.ComplianceReview;

/**
 * Mapper utility for ComplianceReview entity ↔ DTO conversions.
 */
public class ComplianceReviewMapper {

    private ComplianceReviewMapper() {}

    public static ComplianceReview toEntity(ComplianceReviewRequestDTO dto) {
        if (dto == null) return null;
        return ComplianceReview.builder()
                .datasetId(dto.getDatasetId())
                .maskingApplied(dto.getMaskingApplied())
                .retentionPeriod(dto.getRetentionPeriod())
                .encryptionPolicyStatus(dto.getEncryptionPolicyStatus())
                .retentionPolicyStatus(dto.getRetentionPolicyStatus())
                .policyStatus(dto.getPolicyStatus())
                .complianceStatus(dto.getComplianceStatus())
                .build();
    }

    public static ComplianceReviewResponseDTO toResponseDTO(ComplianceReview entity) {
        if (entity == null) return null;
        return ComplianceReviewResponseDTO.builder()
                .id(entity.getId())
                .datasetId(entity.getDatasetId())
                .maskingApplied(entity.getMaskingApplied())
                .retentionPeriod(entity.getRetentionPeriod())
                .encryptionPolicyStatus(entity.getEncryptionPolicyStatus())
                .retentionPolicyStatus(entity.getRetentionPolicyStatus())
                .policyStatus(entity.getPolicyStatus())
                .complianceStatus(entity.getComplianceStatus())
                .lastReviewed(entity.getLastReviewed())
                .build();
    }
}
