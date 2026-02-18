package org.genc.datavista.governanceservice.controller;

import jakarta.validation.Valid;
import org.genc.datavista.governanceservice.dto.ComplianceReviewRequestDTO;
import org.genc.datavista.governanceservice.dto.ComplianceReviewResponseDTO;
import org.genc.datavista.governanceservice.dto.ComplianceReviewUpdateDTO;
import org.genc.datavista.governanceservice.service.ComplianceReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Compliance Review operations.
 * Provides endpoints at /api/v1/compliance_reviews.
 */
@RestController
@RequestMapping("/api/v1/compliance_reviews")
@CrossOrigin(origins = "*")
public class ComplianceReviewController {

    private final ComplianceReviewService reviewService;

    public ComplianceReviewController(ComplianceReviewService reviewService) {
        this.reviewService = reviewService;
    }

    /**
     * GET /api/v1/compliance_reviews - Fetch all compliance reviews.
     */
    @GetMapping
    public ResponseEntity<List<ComplianceReviewResponseDTO>> getAllReviews() {
        return ResponseEntity.ok(reviewService.getAllReviews());
    }

    /**
     * GET /api/v1/compliance_reviews/{id} - Fetch single review details.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ComplianceReviewResponseDTO> getReviewById(@PathVariable Long id) {
        return ResponseEntity.ok(reviewService.getReviewById(id));
    }

    /**
     * POST /api/v1/compliance_reviews - Create a new compliance review.
     */
    @PostMapping
    public ResponseEntity<ComplianceReviewResponseDTO> createReview(
            @Valid @RequestBody ComplianceReviewRequestDTO requestDTO) {
        ComplianceReviewResponseDTO created = reviewService.createReview(requestDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * PATCH /api/v1/compliance_reviews/{id} - Update an existing review.
     */
    @PatchMapping("/{id}")
    public ResponseEntity<ComplianceReviewResponseDTO> updateReview(
            @PathVariable Long id,
            @RequestBody ComplianceReviewUpdateDTO updateDTO) {
        return ResponseEntity.ok(reviewService.updateReview(id, updateDTO));
    }
}
