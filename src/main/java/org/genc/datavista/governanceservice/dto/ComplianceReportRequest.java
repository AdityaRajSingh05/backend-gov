package org.genc.datavista.governanceservice.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceReportRequest {

    @JsonProperty("dataset_name")
    private String datasetName;

    @JsonProperty("retention_period")
    private String retentionPeriod;

    @JsonProperty("is_encrypted")
    private Boolean isEncrypted;

    @JsonProperty("policy_status")
    private String policyStatus;
}