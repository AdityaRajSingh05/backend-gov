package org.genc.datavista.governanceservice.service;


import org.genc.datavista.governanceservice.dto.ComplianceReportRequest;
import org.genc.datavista.governanceservice.entity.ComplianceReport;
import org.genc.datavista.governanceservice.repository.ComplianceReportRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
    public class ComplianceService {

        @Autowired
        private ComplianceReportRepository repository;

        public void saveComplianceReport(ComplianceReportRequest request) {
            ComplianceReport report = ComplianceReport.builder()
                    .datasetName(request.getDatasetName())
                    .retentionPeriod(request.getRetentionPeriod())
                    .isEncrypted(request.getIsEncrypted() != null ? request.getIsEncrypted() : false)
                    .policyStatus(request.getPolicyStatus() != null ? request.getPolicyStatus() : "UNDER_REVIEW")
                    .lastReviewedAt(LocalDateTime.now())
                    .build();

            repository.save(report);
        }
    }



