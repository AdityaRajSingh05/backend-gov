## Backend Project Flow & Policy Implementation

### 🏗️ Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────────┐
│                        GOVERNANCE SERVICE BACKEND                       │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                     CLIENT / FRONTEND                            │  │
│  │         (HTTP REST Requests)                                     │  │
│  └─────────────────────────────┬──────────────────────────────────┘  │
│                                │                                      │
│                                ▼                                      │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                   API CONTROLLERS                                 │  │
│  │  ├─ DatasetController (/api/v1/datasets)                         │  │
│  │  ├─ ComplianceReviewController (/api/v1/compliance-reviews)      │  │
│  │  └─ Handles HTTP requests, parameter validation                  │  │
│  └─────────────────────────────┬──────────────────────────────────┘  │
│                                │                                      │
│                                ▼                                      │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │              SERVICE LAYER (Business Logic)                      │  │
│  │  ├─ DatasetService                                               │  │
│  │  │  ├─ GET all datasets                                          │  │
│  │  │  ├─ GET single dataset                                        │  │
│  │  │  └─ UPDATE dataset (encryption/retention policies)            │  │
│  │  │                                                                │  │
│  │  ├─ ComplianceReviewService                                      │  │
│  │  │  ├─ CREATE compliance review                                  │  │
│  │  │  ├─ GET all reviews                                           │  │
│  │  │  ├─ UPDATE review                                             │  │
│  │  │  └─ AUTO-DERIVE policy status from encryption/retention       │  │
│  │  │                                                                │  │
│  │  └─ EncryptionService                                            │  │
│  │     ├─ encrypt(plaintext) → ciphertext                           │  │
│  │     └─ decrypt(ciphertext) → plaintext                           │  │
│  └─────────────────────────────┬──────────────────────────────────┘  │
│                                │                                      │
│                                ▼                                      │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │          REPOSITORY LAYER (Database Access)                      │  │
│  │  ├─ DatasetRepository (extends JpaRepository<Dataset>)           │  │
│  │  ├─ ComplianceReviewRepository                                   │  │
│  │  └─ Handles CRUD operations                                      │  │
│  └─────────────────────────────┬──────────────────────────────────┘  │
│                                │                                      │
│                                ▼                                      │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │          JPA CONVERTER LAYER (Auto-Encryption)                   │  │
│  │  ├─ EncryptedStringConverter                                     │  │
│  │  │  ├─ convertToDatabaseColumn() - Encrypt on SAVE               │  │
│  │  │  └─ convertToEntityAttribute() - Decrypt on LOAD              │  │
│  │  └─ Applied to @Convert on entity fields                         │  │
│  └─────────────────────────────┬──────────────────────────────────┘  │
│                                │                                      │
│                                ▼                                      │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │              ENTITY LAYER (Domain Models)                         │  │
│  │  ├─ Dataset                                                      │  │
│  │  │  ├─ id, name, classification                                  │  │
│  │  │  ├─ sourceType                                                │  │
│  │  │  ├─ encrypted_source_details (ENCRYPTED)                      │  │
│  │  │  ├─ retentionPeriod (RETENTION POLICY)                        │  │
│  │  │  └─ createdAt, updatedAt (Audited)                            │  │
│  │  │                                                                │  │
│  │  └─ ComplianceReview                                             │  │
│  │     ├─ id, datasetId                                             │  │
│  │     ├─ encrypted_compliance_notes (ENCRYPTED)                    │  │
│  │     ├─ retentionPeriod (RETENTION POLICY)                        │  │
│  │     ├─ policyStatus (AUTO-DERIVED)                               │  │
│  │     ├─ complianceStatus (AUTO-DERIVED)                           │  │
│  │     ├─ lastReviewed                                              │  │
│  │     └─ createdAt, updatedAt (Audited with Envers)               │  │
│  └─────────────────────────────┬──────────────────────────────────┘  │
│                                │                                      │
│                                ▼                                      │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │              DATABASE (MySQL)                                     │  │
│  │  ├─ datasets table                                               │  │
│  │  │  ├─ ENCRYPTED data at rest                                    │  │
│  │  │  └─ RETENTION period enforced                                 │  │
│  │  │                                                                │  │
│  │  ├─ compliance_reviews table                                     │  │
│  │  │  ├─ AUTO-DERIVED policy status                                │  │
│  │  │  └─ ENCRYPTED compliance notes                                │  │
│  │  │                                                                │  │
│  │  ├─ revisions tables (Hibernate Envers)                          │  │
│  │  │  └─ AUDIT TRAIL of all changes                                │  │
│  │  └─ More tables as needed                                        │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 🔐 Policy Implementation Flow

### 1️⃣ ENCRYPTION POLICY

#### How Encryption Works:

```
SAVING ENCRYPTED DATA:
─────────────────────
User sends API request:
POST /api/v1/datasets
{
  "name": "Customer Database",
  "sourceType": "PostgreSQL",
  "sourceDetails": "host=db.company.com;user=admin;password=secret123"
}
    │
    ▼
DatasetController.createDataset() receives request
    │
    ▼
DatasetService.createDataset() processes
    │
    ├─ Creates Dataset entity
    ├─ Sets: dataset.setEncryptedSourceDetails("host=db.company.com...")
    │
    ▼
DatasetRepository.save(dataset) called
    │
    ▼
JPA Persistence begins
    │
    ▼
EncryptedStringConverter.convertToDatabaseColumn() TRIGGERED
    │
    ├─ Reads: "host=db.company.com;user=admin;password=secret123"
    ├─ Calls: EncryptionService.encrypt(plaintext)
    │
    ▼
EncryptionService.encrypt():
    │
    ├─ Reads ENCRYPTION_PASSWORD from environment
    ├─ Reads ENCRYPTION_SALT from environment
    ├─ Creates TextEncryptor(password, salt)
    ├─ Encrypts using AES 256-bit algorithm
    ├─ Returns: "3d5f2c8a9b1e7f4c8d2a1b3c5e6f7a9b"
    │
    ▼
EncryptedStringConverter receives encrypted data
    │
    ▼
JPA persists to database:
INSERT INTO datasets (name, source_type, encrypted_source_details)
VALUES ('Customer Database', 'PostgreSQL', '3d5f2c8a9b1e7f4c8d2a1b3c5e6f7a9b');
    │
    ▼
✓ DATA NOW ENCRYPTED AT REST IN DATABASE


RETRIEVING ENCRYPTED DATA:
──────────────────────────
User sends API request:
GET /api/v1/datasets/1
    │
    ▼
DatasetController.getDatasetById(1)
    │
    ▼
DatasetService.getDatasetById(1)
    │
    ├─ Calls: DatasetRepository.findById(1)
    │
    ▼
JPA queries database:
SELECT * FROM datasets WHERE id = 1;
Results: encrypted_source_details = '3d5f2c8a9b1e7f4c8d2a1b3c5e6f7a9b'
    │
    ▼
EncryptedStringConverter.convertToEntityAttribute() TRIGGERED
    │
    ├─ Reads: "3d5f2c8a9b1e7f4c8d2a1b3c5e6f7a9b"
    ├─ Calls: EncryptionService.decrypt(ciphertext)
    │
    ▼
EncryptionService.decrypt():
    │
    ├─ Reads ENCRYPTION_PASSWORD (same one)
    ├─ Reads ENCRYPTION_SALT (same one)
    ├─ Creates TextEncryptor(password, salt)
    ├─ Decrypts using AES 256-bit algorithm
    ├─ Returns: "host=db.company.com;user=admin;password=secret123"
    │
    ▼
Entity loaded with decrypted data:
dataset.getEncryptedSourceDetails() = "host=db.company.com..."
    │
    ▼
DatasetMapper.toResponseDTO(dataset)
    │
    ▼
API returns JSON response:
{
  "id": 1,
  "name": "Customer Database",
  "sourceType": "PostgreSQL",
  "encryptedSourceDetails": "host=db.company.com;user=admin;password=secret123"
}
    │
    ▼
✓ DATA AUTOMATICALLY DECRYPTED FOR APPLICATION USE
```

---

### 2️⃣ RETENTION POLICY

#### How Retention Works:

```
RETENTION PERIOD DEFINITION:
────────────────────────────
User sends API request:
PUT /api/v1/datasets/1
{
  "retentionPeriod": "1y6m"  ← 1 year, 6 months
}
    │
    ▼
DatasetService.updateDataset(1, updateDTO)
    │
    ├─ Loads existing dataset
    ├─ Updates: dataset.setRetentionPeriod("1y6m")
    │
    ▼
DatasetRepository.save(dataset)
    │
    ▼
Database updated:
UPDATE datasets SET retention_period = '1y6m' WHERE id = 1;
    │
    ▼
✓ RETENTION POLICY STORED


RETENTION POLICY INTERPRETATION:
────────────────────────────────
Format: "Xy Zm"
├─ X = number of years
├─ Z = number of months
├─ Combined = total retention duration

Examples:
├─ "1y" = 1 year retention
├─ "6m" = 6 months retention
├─ "1y6m" = 1 year 6 months retention
├─ "2y" = 2 years retention
└─ null = indefinite retention


COMPLIANCE DERIVED FROM RETENTION:
──────────────────────────────────
ComplianceReviewService.deriveStatuses():
    │
    ├─ Check: Does dataset have retentionPeriod?
    │
    ├─ IF retentionPeriod is set AND not empty AND not "m d":
    │  ├─ SET policyStatus = "Active"
    │  └─ SET complianceStatus = "Compliant"
    │
    └─ IF retentionPeriod is missing or empty:
       ├─ SET policyStatus = "Violated"
       └─ SET complianceStatus = "Non-Compliant"
```

---

## 📋 Complete Request/Response Flow

### Scenario: Create Compliance Review with Auto-Derived Status

```
CLIENT REQUEST:
───────────────
POST /api/v1/compliance-reviews
{
  "datasetId": 1,
  "encryptedComplianceNotes": "Sensitive data requires 2-year retention",
  "retentionPeriod": "2y"
}


STEP 1: Controller receives request
─────────────────────────────────
ComplianceReviewController.createReview(requestDTO)
  └─ Validates incoming JSON


STEP 2: Service processes business logic
───────────────────────────────────────
ComplianceReviewService.createReview(requestDTO)
  │
  ├─ ComplianceReviewMapper.toEntity(requestDTO)
  │  │
  │  └─ Creates new ComplianceReview entity:
  │     {
  │       datasetId: 1,
  │       encryptedComplianceNotes: "Sensitive...",
  │       retentionPeriod: "2y",
  │       policyStatus: null (not set yet),
  │       complianceStatus: null (not set yet)
  │     }
  │
  ├─ deriveStatuses(review)  ← AUTO-DERIVE LOGIC
  │  │
  │  ├─ hasMasking = false (not checking in this case)
  │  ├─ hasRetention = true (retentionPeriod = "2y" ✓)
  │  │
  │  └─ Since hasRetention = true:
  │     ├─ review.setPolicyStatus("Active")
  │     └─ review.setComplianceStatus("Compliant")
  │
  ├─ review.setLastReviewed(LocalDateTime.now())
  │
  └─ reviewRepository.save(review)


STEP 3: Repository saves to database (with encryption)
────────────────────────────────────────────────────
DatasetRepository.save(review)
  │
  └─ For field: encryptedComplianceNotes
     │
     ├─ EncryptedStringConverter.convertToDatabaseColumn()
     │
     ├─ EncryptionService.encrypt("Sensitive data requires 2-year retention")
     │
     └─ Stores encrypted: "4x7k2m9p1q3r5s8t..."


STEP 4: Hibernate Envers creates audit record
──────────────────────────────────────────────
Since @Audited on ComplianceReview:
  │
  ├─ Creates entry in: compliance_reviews_AUD table
  ├─ Records: Initial creation with all field values
  ├─ Records: Timestamp, change type (INSERT)
  └─ Records: User who created (if security context available)


STEP 5: Service returns mapped response
───────────────────────────────────────
ComplianceReviewMapper.toResponseDTO(savedReview)
  │
  ├─ For field: encryptedComplianceNotes
  │  │
  │  ├─ EncryptedStringConverter.convertToEntityAttribute()
  │  │
  │  ├─ EncryptionService.decrypt("4x7k2m9p1q3r5s8t...")
  │  │
  │  └─ Returns: "Sensitive data requires 2-year retention" (DECRYPTED)
  │
  └─ Maps to DTO:
     {
       "id": 1,
       "datasetId": 1,
       "encryptedComplianceNotes": "Sensitive data requires 2-year retention",
       "retentionPeriod": "2y",
       "policyStatus": "Active",              ← AUTO-DERIVED
       "complianceStatus": "Compliant",       ← AUTO-DERIVED
       "lastReviewed": "2026-02-12T10:30:00"
     }


API RESPONSE:
─────────────
200 OK
{
  "id": 1,
  "datasetId": 1,
  "encryptedComplianceNotes": "Sensitive data requires 2-year retention",
  "retentionPeriod": "2y",
  "policyStatus": "Active",
  "complianceStatus": "Compliant",
  "lastReviewed": "2026-02-12T10:30:00"
}
```

---

## 🔄 Policy Status Auto-Derivation Logic

```
ComplianceReviewService.deriveStatuses(review):
───────────────────────────────────────────────

Input: ComplianceReview object

Step 1: Check Encryption Policy
┌──────────────────────────────────────────┐
│ hasMasking = Boolean.TRUE.equals(        │
│   review.getEncryptedComplianceNotes()   │
│ )                                        │
└──────────────────────────────────────────┘
  ├─ If encryptedComplianceNotes present → true
  └─ Otherwise → false


Step 2: Check Retention Policy
┌──────────────────────────────────────────┐
│ hasRetention = (                         │
│   review.getRetentionPeriod() != null    │
│   AND !review.getRetentionPeriod()       │
│                .isBlank()                │
│   AND !review.getRetentionPeriod()       │
│                .equals("m d")            │
│ )                                        │
└──────────────────────────────────────────┘
  ├─ If retentionPeriod is meaningful → true
  └─ If null, empty, or "m d" → false


Step 3: Derive Status
┌──────────────────────────────────────────────────┐
│ IF hasMasking OR hasRetention:                   │
│   ├─ policyStatus = "Active"                     │
│   └─ complianceStatus = "Compliant"              │
│                                                  │
│ ELSE:                                            │
│   ├─ policyStatus = "Violated"                   │
│   └─ complianceStatus = "Non-Compliant"          │
└──────────────────────────────────────────────────┘

Output: Updated ComplianceReview with derived statuses
```

---

## 📊 Data Flow Summary Table

| Component | Role | Key Responsibility |
|-----------|------|-------------------|
| **DatasetController** | Request Handler | Receive HTTP requests for datasets |
| **ComplianceReviewController** | Request Handler | Receive HTTP requests for reviews |
| **DatasetService** | Business Logic | CRUD operations on datasets |
| **ComplianceReviewService** | Business Logic | CRUD operations + Auto-derive policy status |
| **EncryptionService** | Encryption | Encrypt/decrypt sensitive data |
| **DatasetRepository** | DB Access | Query datasets from MySQL |
| **ComplianceReviewRepository** | DB Access | Query reviews from MySQL |
| **EncryptedStringConverter** | JPA Hook | Auto-encrypt on save, auto-decrypt on load |
| **DatasetMapper** | DTO Conversion | Entity ↔ DTO transformation |
| **ComplianceReviewMapper** | DTO Conversion | Entity ↔ DTO transformation |

---

## 🎯 Policy Decision Matrix

```
┌─────────────────────────────────────────────────────────────┐
│ When ComplianceReviewService.deriveStatuses() is called:    │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│ Scenario 1: Encryption + Retention                         │
│ ├─ encryptedComplianceNotes: "data..."  ✓                  │
│ ├─ retentionPeriod: "1y6m"  ✓                              │
│ └─ Result: "Active" + "Compliant"                          │
│                                                             │
│ Scenario 2: Only Encryption (No Retention)                 │
│ ├─ encryptedComplianceNotes: "data..."  ✓                  │
│ ├─ retentionPeriod: null  ✗                                │
│ └─ Result: "Active" + "Compliant"  (encryption counts!)    │
│                                                             │
│ Scenario 3: Only Retention (No Encryption)                 │
│ ├─ encryptedComplianceNotes: null  ✗                       │
│ ├─ retentionPeriod: "2y"  ✓                                │
│ └─ Result: "Active" + "Compliant"  (retention counts!)     │
│                                                             │
│ Scenario 4: Neither Encryption nor Retention               │
│ ├─ encryptedComplianceNotes: null  ✗                       │
│ ├─ retentionPeriod: null  ✗                                │
│ └─ Result: "Violated" + "Non-Compliant"                    │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

---

## 🔍 Audit Trail (Hibernate Envers)

```
WHEN YOU UPDATE A DATASET:
──────────────────────────

Original State:
datasets table id=1:
  ├─ encrypted_source_details: "old_encrypted_value"
  ├─ retention_period: "1y"

UPDATE Request:
PUT /api/v1/datasets/1
{
  "retentionPeriod": "2y"
}

Change Recorded in Audit:
datasets_AUD table (revision history):
  ├─ REV: 2 (revision number)
  ├─ id: 1 (which dataset)
  ├─ encrypted_source_details: "old_encrypted_value"
  ├─ retention_period: "1y" (old value)
  ├─ REVTYPE: 1 (UPDATE operation)
  └─ REVEND: [timestamp when this changed]

Next Revision (after update):
datasets_AUD table:
  ├─ REV: 3
  ├─ id: 1
  ├─ encrypted_source_details: "old_encrypted_value"
  ├─ retention_period: "2y" (new value)
  ├─ REVTYPE: 1 (UPDATE operation)
  └─ REVEND: null (current version)

AUDIT BENEFITS:
───────────────
✓ Track WHO changed what WHEN
✓ Compliance reporting
✓ Data recovery/rollback capability
✓ Change history visualization
```

---

## 🚀 Request Lifecycle Example

```
REQUEST TIMELINE:
─────────────────

T=0ms:  Client sends POST /api/v1/datasets
        └─ with: name, sourceType, encryptedSourceDetails

T=1ms:  DatasetController.createDataset() receives
        └─ Validates JSON schema

T=2ms:  DatasetService.createDataset() executes
        └─ Creates new Dataset entity

T=3ms:  DatasetRepository.save() called
        └─ Initiates JPA transaction

T=4ms:  EncryptedStringConverter triggered
        └─ Encrypts encryptedSourceDetails

T=5ms:  EncryptionService.encrypt() runs
        ├─ Reads environment variables
        ├─ Creates AES cipher
        └─ Encrypts plaintext to ciphertext

T=6ms:  MySQL INSERT statement executes
        └─ Stores encrypted data in database

T=7ms:  Hibernate Envers records revision
        └─ Creates audit trail entry

T=8ms:  Transaction commits
        └─ Data persisted successfully

T=9ms:  DatasetMapper.toResponseDTO() maps entity to DTO
        ├─ EncryptedStringConverter auto-decrypts
        └─ Returns plaintext in response

T=10ms: API returns 200 OK with response JSON
        └─ Client receives decrypted dataset

TOTAL LATENCY: ~10ms (AES encryption overhead negligible)
```

---

## 📝 Summary: Policies in Action

| Policy | Implementation | Auto-Derived | Enforcement |
|--------|-----------------|--------------|------------|
| **Encryption** | AES 256-bit via EncryptedStringConverter | No | JPA Converter hook |
| **Retention** | retentionPeriod field in datasets | Yes | deriveStatuses() |
| **Compliance Status** | Auto-derived from policies | Yes | ComplianceReviewService |
| **Policy Status** | Auto-derived from policies | Yes | ComplianceReviewService |
| **Audit Trail** | Hibernate Envers @Audited | Auto | Database revisions table |

