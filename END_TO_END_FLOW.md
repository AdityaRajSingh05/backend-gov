## Complete Integration: Encryption + Retention Policies

### 🎯 End-to-End Example: Governance Flow

```
SCENARIO: Company needs to store customer data with encryption and 1-year retention
──────────────────────────────────────────────────────────────────────────────────

STEP 1: Create Dataset
──────────────────────
POST /api/v1/datasets
{
  "name": "Customer Personal Info",
  "classification": "Sensitive",
  "sourceType": "MySQL",
  "encryptedSourceDetails": "host=192.168.1.100;database=customers;user=reader;password=Secure@Pass123"
}

Backend Processing:
├─ Controller validates request
├─ Service creates Dataset entity
├─ EncryptedStringConverter.convertToDatabaseColumn() called
├─ EncryptionService.encrypt("host=192.168.1.100...") → "4x8k2m9p..."
└─ Stores in database: datasets.encrypted_source_details = "4x8k2m9p..."

Database Result:
INSERT INTO datasets (name, classification, source_type, encrypted_source_details)
VALUES ('Customer Personal Info', 'Sensitive', 'MySQL', '4x8k2m9p...');


STEP 2: Create Compliance Review with Policies
───────────────────────────────────────────────
POST /api/v1/compliance-reviews
{
  "datasetId": 1,
  "encryptedComplianceNotes": "Customer data must be encrypted at rest and retained for 1 year per GDPR",
  "retentionPeriod": "1y"
}

Backend Processing:
├─ Controller receives request
├─ ComplianceReviewService.createReview()
│  │
│  ├─ Maps DTO to Entity
│  │  {
│  │    datasetId: 1,
│  │    encryptedComplianceNotes: "Customer data must...",
│  │    retentionPeriod: "1y",
│  │    policyStatus: null,
│  │    complianceStatus: null,
│  │    maskingApplied: null
│  │  }
│  │
│  └─ deriveStatuses(review)
│     │
│     ├─ hasMasking = (true if encryption present)
│     ├─ hasRetention = (true because retentionPeriod = "1y")
│     │
│     └─ Since hasMasking OR hasRetention = true:
│        ├─ policyStatus = "Active"
│        ├─ complianceStatus = "Compliant"
│        └─ lastReviewed = now()
│
├─ EncryptedStringConverter.convertToDatabaseColumn() called
├─ EncryptionService.encrypt("Customer data must...") → "5y9j3n8q..."
│
└─ reviewRepository.save(review)

Database Result:
INSERT INTO compliance_reviews 
  (dataset_id, encrypted_compliance_notes, retention_period, policy_status, compliance_status)
VALUES 
  (1, '5y9j3n8q...', '1y', 'Active', 'Compliant');

Audit Trail Created:
INSERT INTO compliance_reviews_AUD
  (REV, dataset_id, encrypted_compliance_notes, retention_period, policy_status, compliance_status, REVTYPE)
VALUES
  (1, 1, '5y9j3n8q...', '1y', 'Active', 'Compliant', 0);  ← 0 = INSERT


STEP 3: Update Dataset Retention Policy
────────────────────────────────────────
PUT /api/v1/datasets/1
{
  "retentionPeriod": "2y"  ← Update to 2 years
}

Backend Processing:
├─ Load existing dataset
├─ Update retentionPeriod: "1y" → "2y"
├─ Save to database
│
└─ Database Updated:
   UPDATE datasets SET retention_period = '2y' WHERE id = 1;


STEP 4: Retrieve and Verify Everything Works
──────────────────────────────────────────────
GET /api/v1/datasets/1

Backend Processing:
├─ datasetRepository.findById(1)
│  │
│  └─ SQL: SELECT * FROM datasets WHERE id = 1;
│     Result: encrypted_source_details = '4x8k2m9p...'
│
├─ EncryptedStringConverter.convertToEntityAttribute() called
├─ EncryptionService.decrypt('4x8k2m9p...') 
│  └─ Returns: "host=192.168.1.100;database=customers..."
│
├─ DatasetMapper.toResponseDTO()
│
└─ Returns to client:
{
  "id": 1,
  "name": "Customer Personal Info",
  "classification": "Sensitive",
  "sourceType": "MySQL",
  "encryptedSourceDetails": "host=192.168.1.100;database=customers;user=reader;password=Secure@Pass123",
  "retentionPeriod": "2y"
}

GET /api/v1/compliance-reviews/1

Backend Processing:
├─ reviewRepository.findById(1)
│  │
│  └─ SQL: SELECT * FROM compliance_reviews WHERE id = 1;
│     Results:
│       encrypted_compliance_notes = '5y9j3n8q...'
│       retention_period = '1y'
│       policy_status = 'Active'
│       compliance_status = 'Compliant'
│
├─ EncryptedStringConverter.convertToEntityAttribute() called
├─ EncryptionService.decrypt('5y9j3n8q...') 
│  └─ Returns: "Customer data must be encrypted..."
│
├─ ComplianceReviewMapper.toResponseDTO()
│
└─ Returns to client:
{
  "id": 1,
  "datasetId": 1,
  "encryptedComplianceNotes": "Customer data must be encrypted at rest and retained for 1 year per GDPR",
  "retentionPeriod": "1y",
  "policyStatus": "Active",
  "complianceStatus": "Compliant",
  "lastReviewed": "2026-02-12T10:30:00"
}
```

---

### 🔐 Security Layers Implemented

```
Layer 1: ENCRYPTION (At Rest in Database)
──────────────────────────────────────────
plaintext: "host=db.company.com;user=admin;password=secret"
          ↓ AES 256-bit encryption
encrypted: "4x8k2m9p1q3r5s8t9u0v1w2x3y4z5a6b"
          ↓ Stored in MySQL
database:  [ENCRYPTED AND UNREADABLE]

Recovery: Only with ENCRYPTION_PASSWORD + ENCRYPTION_SALT

Layer 2: RETENTION POLICY (Time-Based Protection)
────────────────────────────────────────────────
retention_period = "1y"
  ├─ Meaning: Data must be kept for at least 1 year
  ├─ Applied: From creation date until expiration
  ├─ Enforcement: Manual compliance check (deletion after period)
  └─ Audit: Recorded in compliance_reviews table

Layer 3: POLICY COMPLIANCE STATUS (Auto-Derived)
─────────────────────────────────────────────────
compliance_status = "Compliant"
  ├─ Reason: Has encryption OR retention defined
  ├─ Auto-derived: ComplianceReviewService.deriveStatuses()
  ├─ Updated: Whenever encryption or retention changes
  └─ Benefit: Real-time compliance visibility

Layer 4: AUDIT TRAIL (Change History)
──────────────────────────────────────
@Audited annotation on entities
  ├─ Records: Every INSERT, UPDATE, DELETE
  ├─ Stored in: [TableName]_AUD tables
  ├─ Includes: REV, REVTYPE, REVEND timestamps
  └─ Purpose: Compliance reporting & forensics

Layer 5: API-LEVEL VALIDATION
─────────────────────────────
Controllers validate:
  ├─ Encryption field not empty
  ├─ Retention period format valid
  ├─ Dataset exists before creating review
  └─ Returns 404/400 on validation failure
```

---

### 📊 Data Protection Workflow

```
┌─────────────────────────────────────────────────────────┐
│         GOVERNANCE SERVICE DATA PROTECTION              │
├─────────────────────────────────────────────────────────┤
│                                                         │
│  INPUT (Plain Sensitive Data)                           │
│  ─────────────────────────────                          │
│  "Database password: MySecure@Pass123"                  │
│                    │                                    │
│                    ▼                                    │
│  ENCRYPTION LAYER                                       │
│  ─────────────────                                      │
│  Input → AES256 + Password + Salt → Output             │
│  "MySecure@Pass123" → "3d5f2c8a9b1e7f4c..."            │
│                    │                                    │
│                    ▼                                    │
│  DATABASE STORAGE (Encrypted)                           │
│  ──────────────────────────────                         │
│  encrypted_source_details = "3d5f2c8a9b1e7f4c..."      │
│  retention_period = "1y"  (auto-compliance)            │
│  policy_status = "Active"  (auto-derived)              │
│  compliance_status = "Compliant"  (auto-derived)       │
│                    │                                    │
│                    ▼                                    │
│  APPLICATION USAGE (Decrypted On-Demand)                │
│  ──────────────────────────────────────                │
│  Decrypt → "MySecure@Pass123" → Use in app             │
│                    │                                    │
│                    ▼                                    │
│  AUDIT LOGGING (Change History)                        │
│  ──────────────────────────────                        │
│  [Revision #N] Changed by [User] at [Time]             │
│  Before: "1y" → After: "2y"                            │
│                    │                                    │
│                    ▼                                    │
│  COMPLIANCE REPORT                                      │
│  ────────────────                                      │
│  ✓ Data Encrypted: YES                                 │
│  ✓ Retention Policy: 1 year                            │
│  ✓ Compliance Status: COMPLIANT                        │
│  ✓ Audit Trail: Available                              │
│                                                         │
└─────────────────────────────────────────────────────────┘
```

---

### 🎭 Component Interaction Map

```
CLIENT REQUEST
     │
     ▼
┌─────────────────────┐
│ CONTROLLER LAYER    │
│ ├─ Validate JSON    │
│ └─ Route request    │
└──────────┬──────────┘
           │
           ▼
┌──────────────────────────┐
│ SERVICE LAYER (Logic)    │
│ ├─ DatasetService        │
│ │  ├─ Get/Create Dataset │
│ │  └─ Update policies    │
│ │                        │
│ ├─ ComplianceReview      │
│ │  ├─ Create Review      │
│ │  └─ deriveStatuses()   │◄──┐
│ │                        │   │
│ └─ EncryptionService     │   │
│    ├─ encrypt()          │   │
│    └─ decrypt()          │   │
└──────────┬───────────────┘   │
           │                   │
           ▼                   │
┌──────────────────────────┐   │
│ MAPPER LAYER             │   │
│ ├─ DatasetMapper         │   │
│ └─ ComplianceReviewMapper│   │
└──────────┬───────────────┘   │
           │                   │
           ▼                   │
┌──────────────────────────┐   │
│ REPOSITORY LAYER         │   │
│ (Database Access)        │   │
│ ├─ findAll()             │   │
│ ├─ findById()            │   │
│ └─ save()                │   │
└──────────┬───────────────┘   │
           │                   │
           ▼                   │
┌──────────────────────────┐   │
│ CONVERTER LAYER          │   │
│ EncryptedStringConverter │   │
│ ├─ convertTo             │   │
│ │  DatabaseColumn()      │◄──┼─ Triggered on
│ │  (Encrypt on SAVE)     │   │  every save
│ │                        │   │
│ └─ convertToEntity       │   │
│    Attribute()           │
│    (Decrypt on LOAD)     │
└──────────┬───────────────┘
           │
           ▼
┌──────────────────────────┐
│ DATABASE LAYER           │
│ ├─ datasets              │
│ │  (encrypted at rest)   │
│ ├─ compliance_reviews    │
│ │  (encrypted at rest)   │
│ ├─ datasets_AUD          │
│ │  (audit trail)         │
│ └─ compliance_reviews_AUD│
│    (audit trail)         │
└──────────────────────────┘
```

---

### ✅ Compliance Verification Checklist

```
ENCRYPTION POLICY
─────────────────
✓ Sensitive fields encrypted: YES
  ├─ Dataset.encrypted_source_details: @Convert (AES 256)
  └─ ComplianceReview.encrypted_compliance_notes: @Convert (AES 256)

✓ Encryption at rest: YES
  ├─ Database stores ciphertext
  └─ Cannot read raw database values

✓ Encryption key secure: YES
  ├─ ENCRYPTION_PASSWORD: Environment variable
  ├─ ENCRYPTION_SALT: Environment variable
  └─ Not hardcoded in source

✓ Transparent encryption/decryption: YES
  ├─ Auto-encrypt on save (JPA Converter)
  └─ Auto-decrypt on load (JPA Converter)


RETENTION POLICY
────────────────
✓ Retention period defined: YES
  └─ retention_period field in entities

✓ Compliance status tracked: YES
  ├─ policy_status: "Active" or "Violated"
  └─ compliance_status: "Compliant" or "Non-Compliant"

✓ Auto-derived status: YES
  └─ deriveStatuses() updates on every operation

✓ Audit trail maintained: YES
  ├─ datasets_AUD table (via Hibernate Envers)
  └─ compliance_reviews_AUD table (via Hibernate Envers)


OPERATIONAL SECURITY
────────────────────
✓ Audit logging enabled: YES
  ├─ @Audited on all entities
  ├─ Envers revision tracking active
  └─ History preserved in _AUD tables

✓ Transaction management: YES
  ├─ @Transactional on services
  └─ Data integrity guaranteed

✓ Exception handling: YES
  ├─ GlobalExceptionHandler configured
  ├─ ResourceNotFoundException caught
  └─ Proper HTTP status codes returned

✓ CORS configured: YES
  └─ @CrossOrigin on controllers
```

---

### 📈 Policy Status Scenarios

```
SCENARIO 1: COMPLIANT (Full Protection)
────────────────────────────────────────
encrypted_source_details: "Secret123" (encrypted)
encrypted_compliance_notes: "Protected" (encrypted)
retention_period: "1y"
policyStatus: "Active"
complianceStatus: "Compliant"

→ Data is encrypted AND retention policy exists


SCENARIO 2: PARTIALLY COMPLIANT (Encryption Only)
──────────────────────────────────────────────────
encrypted_source_details: "Secret123" (encrypted)
encrypted_compliance_notes: "Protected" (encrypted)
retention_period: null
policyStatus: "Active"
complianceStatus: "Compliant"

→ Data is encrypted, satisfies compliance


SCENARIO 3: NON-COMPLIANT (Missing Policies)
──────────────────────────────────────────────
encrypted_source_details: null
encrypted_compliance_notes: null
retention_period: null
policyStatus: "Violated"
complianceStatus: "Non-Compliant"

→ No encryption, no retention = non-compliant


SCENARIO 4: DEGRADED (Retention Only)
──────────────────────────────────────
encrypted_source_details: null
encrypted_compliance_notes: null
retention_period: "2y"
policyStatus: "Active"
complianceStatus: "Compliant"

→ Retention policy exists, still considered compliant
  (but encryption is recommended)
```

---

### 🔄 Continuous Compliance Monitoring

```
DAILY COMPLIANCE CHECK:
───────────────────────

Query all ComplianceReviews where complianceStatus != "Compliant"

If non-compliant reviews found:
├─ Alert: Dataset missing encryption or retention policy
├─ Action: Require policy update
├─ Timeline: 7 days to remediate
└─ Escalation: Violates data governance standards


MONTHLY RETENTION AUDIT:
────────────────────────

For each dataset with retention_period:
├─ Calculate: creation_date + retention_period = expiration_date
├─ If today > expiration_date:
│  ├─ Data should be marked for deletion
│  ├─ Compliance review updated
│  └─ Audit trail recorded
│
└─ Report: Datasets approaching retention expiration


QUARTERLY COMPLIANCE REPORT:
────────────────────────────

SELECT COUNT(*) as total_datasets,
       COUNT(*) FILTER (WHERE complianceStatus = 'Compliant') as compliant_count
FROM datasets d
JOIN compliance_reviews cr ON d.id = cr.dataset_id

Result:
├─ Total Datasets: 150
├─ Compliant: 145 (96.7%)
├─ Non-Compliant: 5 (3.3%)
└─ Recommendation: Remediate 5 datasets
```

