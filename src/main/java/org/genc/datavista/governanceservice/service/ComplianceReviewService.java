package org.genc.datavista.governanceservice.service;

import org.genc.datavista.governanceservice.dto.ComplianceReviewRequestDTO;
import org.genc.datavista.governanceservice.dto.ComplianceReviewResponseDTO;
import org.genc.datavista.governanceservice.dto.ComplianceReviewUpdateDTO;
import org.genc.datavista.governanceservice.entity.ComplianceReview;
import org.genc.datavista.governanceservice.exception.ResourceNotFoundException;
import org.genc.datavista.governanceservice.mapping.ComplianceReviewMapper;
import org.genc.datavista.governanceservice.repository.ComplianceReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service layer for ComplianceReview operations.
 * Auto-derives policyStatus and complianceStatus from masking/retention.
 */
@Service
@Transactional
public class ComplianceReviewService {

    private final ComplianceReviewRepository reviewRepository;

    public ComplianceReviewService(ComplianceReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    /**
     * Fetches all compliance reviews.
     */
    @Transactional(readOnly = true)
    public List<ComplianceReviewResponseDTO> getAllReviews() {
        return reviewRepository.findAll().stream()
                .map(ComplianceReviewMapper::toResponseDTO)
                .toList();
    }

    /**
     * Fetches a single review by ID.
     */
    @Transactional(readOnly = true)
    public ComplianceReviewResponseDTO getReviewById(Long id) {
        ComplianceReview review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance review not found with id: " + id));
        return ComplianceReviewMapper.toResponseDTO(review);
    }

    /**
     * Creates a new compliance review.
     * Auto-derives policyStatus and complianceStatus if not provided.
     */
    public ComplianceReviewResponseDTO createReview(ComplianceReviewRequestDTO requestDTO) {
        ComplianceReview review = ComplianceReviewMapper.toEntity(requestDTO);

        // Auto-derive status if not explicitly provided
        deriveStatuses(review);
        review.setLastReviewed(LocalDateTime.now());

        ComplianceReview saved = reviewRepository.save(review);
        return ComplianceReviewMapper.toResponseDTO(saved);
    }

    /**
     * Updates an existing compliance review.
     * Auto-derives policyStatus and complianceStatus from masking/retention.
     */
    public ComplianceReviewResponseDTO updateReview(Long id, ComplianceReviewUpdateDTO updateDTO) {
        ComplianceReview review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance review not found with id: " + id));

        if (updateDTO.getDatasetId() != null) {
            review.setDatasetId(updateDTO.getDatasetId());
        }
        if (updateDTO.getMaskingApplied() != null) {
            review.setMaskingApplied(updateDTO.getMaskingApplied());
        }
        if (updateDTO.getRetentionPeriod() != null) {
            review.setRetentionPeriod(updateDTO.getRetentionPeriod());
        }
        if (updateDTO.getEncryptionPolicyStatus() != null) {
            review.setEncryptionPolicyStatus(updateDTO.getEncryptionPolicyStatus());
        }
        if (updateDTO.getRetentionPolicyStatus() != null) {
            review.setRetentionPolicyStatus(updateDTO.getRetentionPolicyStatus());
        }
        if (updateDTO.getPolicyStatus() != null) {
            review.setPolicyStatus(updateDTO.getPolicyStatus());
        }
        if (updateDTO.getComplianceStatus() != null) {
            review.setComplianceStatus(updateDTO.getComplianceStatus());
        }

        // Auto-derive statuses
        deriveStatuses(review);
        review.setLastReviewed(LocalDateTime.now());

        ComplianceReview saved = reviewRepository.save(review);
        return ComplianceReviewMapper.toResponseDTO(saved);
    }

    /**
     * Auto-derives encryptionPolicyStatus and retentionPolicyStatus independently.
     * 
     * Encryption Policy: ACTIVE if maskingApplied=true, VIOLATED otherwise
     * Retention Policy: ACTIVE if retentionPeriod is set and valid, VIOLATED otherwise
     * Overall policyStatus: ACTIVE only if both are ACTIVE, else VIOLATED
     * complianceStatus: COMPLIANT if both ACTIVE, NON_COMPLIANT otherwise
     */
    private void deriveStatuses(ComplianceReview review) {
        // Check Encryption Policy (based on masking)
        boolean isEncryptionActive = Boolean.TRUE.equals(review.getMaskingApplied());
        String encryptionStatus = isEncryptionActive ? "ACTIVE" : "VIOLATED";
        review.setEncryptionPolicyStatus(encryptionStatus);

        // Check Retention Policy (based on retention period)
        boolean isRetentionActive = review.getRetentionPeriod() != null
                && !review.getRetentionPeriod().isBlank()
                && !review.getRetentionPeriod().equals("m d");
        String retentionStatus = isRetentionActive ? "ACTIVE" : "VIOLATED";
        review.setRetentionPolicyStatus(retentionStatus);

        // Overall policyStatus: ACTIVE only if both policies are ACTIVE
        boolean bothPoliciesActive = isEncryptionActive && isRetentionActive;
        String overallPolicyStatus = bothPoliciesActive ? "ACTIVE" : "VIOLATED";
        review.setPolicyStatus(overallPolicyStatus);

        // Compliance Status: COMPLIANT only if both policies are ACTIVE
        String complianceStatus = bothPoliciesActive ? "COMPLIANT" : "NON_COMPLIANT";
        review.setComplianceStatus(complianceStatus);
    }
}
