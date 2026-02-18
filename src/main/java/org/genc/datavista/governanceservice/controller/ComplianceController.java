package org.genc.datavista.governanceservice.controller;


import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/compliance")
public class ComplianceController {

    @Autowired
    private ComplianceService complianceService;

    @PostMapping("/reports")
    public ResponseEntity<Void> receiveReport(@RequestBody ComplianceReportRequest request) {
        // Log the interception for debugging
        System.out.println("Received compliance data for: " + request.getDatasetName());

        complianceService.saveComplianceReport(request);

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}