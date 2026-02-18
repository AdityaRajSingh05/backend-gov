package org.genc.datavista.governanceservice.repository;

import org.genc.datavista.governanceservice.entity.ComplianceReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for ComplianceReview entity.
 */
@Repository
public interface ComplianceReviewRepository extends JpaRepository<ComplianceReview, Long> {
}
