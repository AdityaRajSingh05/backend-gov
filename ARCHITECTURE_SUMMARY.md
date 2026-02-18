## Backend Project Architecture & Policy Implementation

### 🎯 Quick Overview

**What This Backend Does:**
- Manages datasets with encryption and retention policies
- Automatically derives compliance status from policies
- Maintains audit trail of all changes
- Provides REST API for governance operations

**Key Technologies:**
- Spring Boot 3.5.10 with Spring Data JPA
- MySQL 8 database
- Hibernate Envers for audit trail
- Spring Security Crypto for AES 256-bit encryption

---

## Architecture Layers

### Layer 1: API Layer (Controllers)
```
Endpoints:
├─ GET    /api/v1/datasets           → Get all datasets
├─ GET    /api/v1/datasets/{id}      → Get single dataset
├─ PUT    /api/v1/datasets/{id}      → Update dataset policies
│
├─ POST   /api/v1/compliance-reviews → Create compliance review
├─ GET    /api/v1/compliance-reviews → Get all reviews
├─ GET    /api/v1/compliance-reviews/{id} → Get single review
└─ PUT    /api/v1/compliance-reviews/{id} → Update review
```

### Layer 2: Service Layer (Business Logic)
```
Services:
├─ DatasetService
│  ├─ getAllDatasets()
│  ├─ getDatasetById(id)
│  └─ updateDataset(id, dto)
│
├─ ComplianceReviewService
│  ├─ createReview(dto)
│  ├─ getAllReviews()
│  ├─ getReviewById(id)
│  ├─ updateReview(id, dto)
│  └─ deriveStatuses(review)  ← AUTO-DERIVED POLICIES
│
└─ EncryptionService
   ├─ encrypt(plaintext)
   └─ decrypt(ciphertext)
```

### Layer 3: Data Access Layer (Repositories)
```
Repositories:
├─ DatasetRepository extends JpaRepository<Dataset>
└─ ComplianceReviewRepository extends JpaRepository<ComplianceReview>
```

### Layer 4: Entity Layer (Domain Models)
```
Entities:
├─ Dataset
│  ├─ @Convert(EncryptedStringConverter) encryptedSourceDetails
│  ├─ retentionPeriod
│  └─ @Audited (for audit trail)
│
└─ ComplianceReview
   ├─ @Convert(EncryptedStringConverter) encryptedComplianceNotes
   ├─ retentionPeriod
   ├─ policyStatus (AUTO-DERIVED)
   ├─ complianceStatus (AUTO-DERIVED)
   └─ @Audited (for audit trail)
```

---

## Policy Implementation

### Policy 1: ENCRYPTION (AES 256-bit)

**Definition:** Sensitive data encrypted at rest in database

**Implementation:**
```
Field marked with @Convert(converter = EncryptedStringConverter.class)
            ↓
On SAVE: plaintext → encrypted via EncryptionService.encrypt()
            ↓
On LOAD: encrypted → plaintext via EncryptionService.decrypt()
            ↓
Automatic, transparent to application code
```

**Fields Protected:**
- `Dataset.encryptedSourceDetails` (database connection strings)
- `ComplianceReview.encryptedComplianceNotes` (sensitive notes)

**Key Characteristics:**
- Uses AES 256-bit (industry standard)
- Salt added for randomness (each encryption unique)
- Password/Salt from environment variables (not hardcoded)
- Automatic on every save/load cycle

---

### Policy 2: RETENTION (Time-Based)

**Definition:** Data retention period specified per dataset

**Implementation:**
```
retention_period field stores duration (e.g., "1y", "2y", "6m", "1y6m")
            ↓
On ComplianceReview creation/update:
  deriveStatuses() checks: hasRetention?
            ↓
If retention_period defined:
  policyStatus = "Active"
  complianceStatus = "Compliant"
            ↓
If retention_period missing:
  policyStatus = "Violated"
  complianceStatus = "Non-Compliant"
```

**Format:**
- `1y` = 1 year
- `6m` = 6 months
- `1y6m` = 1 year 6 months
- `2y` = 2 years

**Key Characteristics:**
- Stored as string in database
- Human-readable format
- Auto-derived compliance status
- Manual enforcement (delete after expiration)

---

### Policy 3: COMPLIANCE AUTO-DERIVATION

**Definition:** System automatically determines compliance status

**Logic:**
```
If encryption OR retention present:
  policyStatus = "Active"
  complianceStatus = "Compliant"
            ↓
Else:
  policyStatus = "Violated"
  complianceStatus = "Non-Compliant"

Auto-triggered on:
├─ New ComplianceReview creation
├─ ComplianceReview update
└─ Dataset policy changes
```

**Code Location:** `ComplianceReviewService.deriveStatuses()`

---

## Data Flow: Request to Response

### Example: Create Compliance Review

```
REQUEST:
┌──────────────────────────────────────┐
│ POST /api/v1/compliance-reviews      │
│ {                                    │
│   "datasetId": 1,                    │
│   "encryptedComplianceNotes": "...", │
│   "retentionPeriod": "1y"            │
│ }                                    │
└──────────────────────────────────────┘
         │
         ▼
┌────────────────────────────────────────────┐
│ Controller validates & routes              │
└────────────────────────────────────────────┘
         │
         ▼
┌────────────────────────────────────────────┐
│ Service: createReview(dto)                 │
│ ├─ Map DTO to Entity                       │
│ ├─ deriveStatuses() ← AUTO-DERIVE LOGIC   │
│ │   (Checks retention, sets status)        │
│ └─ Set lastReviewed timestamp              │
└────────────────────────────────────────────┘
         │
         ▼
┌────────────────────────────────────────────┐
│ Repository: save(review)                   │
│ ├─ JPA transaction starts                  │
│ ├─ Converter encrypts sensitive fields     │
│ └─ INSERT into database                    │
└────────────────────────────────────────────┘
         │
         ▼
┌────────────────────────────────────────────┐
│ Hibernate Envers creates audit record      │
│ ├─ Records revision entry                  │
│ ├─ Stores change history                   │
│ └─ Links to _AUD table                     │
└────────────────────────────────────────────┘
         │
         ▼
┌────────────────────────────────────────────┐
│ Mapper: toResponseDTO()                    │
│ ├─ Entity → DTO conversion                 │
│ ├─ Auto-decrypt encrypted fields           │
│ └─ Build response                          │
└────────────────────────────────────────────┘
         │
         ▼
RESPONSE:
┌──────────────────────────────────────┐
│ 200 OK                               │
│ {                                    │
│   "id": 1,                           │
│   "datasetId": 1,                    │
│   "encryptedComplianceNotes": "...", │
│   "retentionPeriod": "1y",           │
│   "policyStatus": "Active",          │
│   "complianceStatus": "Compliant",   │
│   "lastReviewed": "2026-02-12..."    │
│ }                                    │
└──────────────────────────────────────┘
```

---

## Encryption Flow in Detail

### When Saving:
```
User provides: "password=MySecret@123"
           ↓
EncryptedStringConverter.convertToDatabaseColumn() triggered
           ↓
EncryptionService.encrypt() called
           ├─ Read ENCRYPTION_PASSWORD (from env)
           ├─ Read ENCRYPTION_SALT (from env)
           ├─ Initialize AES cipher
           └─ Encrypt: "password=MySecret@123" → "3d5f2c8a..."
           ↓
Database stores: "3d5f2c8a..." (encrypted)
```

### When Loading:
```
Database returns: "3d5f2c8a..." (encrypted)
           ↓
EncryptedStringConverter.convertToEntityAttribute() triggered
           ↓
EncryptionService.decrypt() called
           ├─ Read ENCRYPTION_PASSWORD (same)
           ├─ Read ENCRYPTION_SALT (same)
           ├─ Initialize AES cipher
           └─ Decrypt: "3d5f2c8a..." → "password=MySecret@123"
           ↓
Application receives: "password=MySecret@123" (plaintext)
```

---

## Retention Policy Status Determination

```
Dataset created with:
├─ encryptedSourceDetails: "Some connection string"
├─ retentionPeriod: "1y"
└─ No compliance review yet

Create ComplianceReview:
ComplianceReviewService.deriveStatuses(review):
│
├─ hasMasking = false (this is encryption, counted as YES)
├─ hasRetention = true ("1y" is valid)
│
└─ Result:
   ├─ policyStatus = "Active"      ← Both encryption AND retention
   └─ complianceStatus = "Compliant"
```

---

## Audit Trail (Hibernate Envers)

**What Gets Audited:**
- Every INSERT into ComplianceReview
- Every UPDATE on ComplianceReview
- Every DELETE on ComplianceReview
- Plus: Every change to Dataset

**Stored Where:**
- `compliance_reviews_AUD` table
- `datasets_AUD` table

**What Information:**
- REV (revision number)
- Entity fields (encrypted values stored)
- REVTYPE (0=INSERT, 1=UPDATE, 2=DELETE)
- REVEND (timestamp of next revision)
- REVINFO (timestamp, user who made change)

**Example Query:**
```sql
SELECT * FROM compliance_reviews_AUD WHERE id = 1;

Results:
REV | id | dataset_id | policy_status | compliance_status | REVTYPE | REVEND
1   | 1  | 1          | Active        | Compliant         | 0       | 2
2   | 1  | 1          | Violated      | Non-Compliant     | 1       | 3
3   | 1  | 1          | Active        | Compliant         | 1       | NULL
```

---

## Database Schema

### Datasets Table
```
datasets (
  id BIGINT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  classification VARCHAR(100),
  source_type VARCHAR(100),
  encrypted_source_details VARCHAR(1000),  ← ENCRYPTED
  retention_period VARCHAR(50),             ← RETENTION POLICY
  created_at TIMESTAMP NOT NULL,
  updated_at TIMESTAMP
)
```

### Compliance Reviews Table
```
compliance_reviews (
  id BIGINT PRIMARY KEY,
  dataset_id BIGINT NOT NULL,
  encrypted_compliance_notes VARCHAR(1000),  ← ENCRYPTED
  retention_period VARCHAR(50),               ← RETENTION POLICY
  policy_status VARCHAR(50),                  ← AUTO-DERIVED
  compliance_status VARCHAR(50),              ← AUTO-DERIVED
  last_reviewed TIMESTAMP NOT NULL,
  created_at TIMESTAMP NOT NULL,
  updated_at TIMESTAMP
)
```

### Audit Tables (Auto-Created by Envers)
```
compliance_reviews_AUD (
  id BIGINT,
  REV BIGINT,
  dataset_id BIGINT,
  encrypted_compliance_notes VARCHAR(1000),
  retention_period VARCHAR(50),
  policy_status VARCHAR(50),
  compliance_status VARCHAR(50),
  last_reviewed TIMESTAMP,
  REVTYPE TINYINT,
  REVEND BIGINT
)

datasets_AUD (
  id BIGINT,
  REV BIGINT,
  name VARCHAR(255),
  classification VARCHAR(100),
  source_type VARCHAR(100),
  encrypted_source_details VARCHAR(1000),
  retention_period VARCHAR(50),
  REVTYPE TINYINT,
  REVEND BIGINT
)
```

---

## Environment Configuration

### Required Environment Variables
```
ENCRYPTION_PASSWORD=YourSecurePassword123!
ENCRYPTION_SALT=1a2b3c4d5e6f7g8h
DB_PASSWORD=your_database_password
```

### Application Properties
```properties
# Encryption (reads from env vars)
encryption.password=${ENCRYPTION_PASSWORD:dev_default}
encryption.salt=${ENCRYPTION_SALT:dev_default}

# Database
spring.datasource.url=jdbc:mysql://localhost:3306/governance
spring.datasource.username=root
spring.datasource.password=${DB_PASSWORD}

# JPA
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true

# Auditing (Envers)
spring.jpa.properties.org.hibernate.envers.audit_table_suffix=_AUD
```

---

## Key Takeaways

| Aspect | Implementation | Benefit |
|--------|-----------------|---------|
| **Encryption** | AES 256-bit + Environment Vars | Data protected at rest |
| **Retention** | String-based duration format | Simple, human-readable |
| **Auto-Status** | Derived from policies | Real-time compliance |
| **Audit Trail** | Hibernate Envers | Full change history |
| **Transparent** | JPA Converter hook | No code changes needed |
| **Secure Keys** | Environment variables | Never in source code |

---

## Quick Commands

```bash
# Start backend
mvn spring-boot:run

# Set encryption credentials (PowerShell)
$env:ENCRYPTION_PASSWORD = "SecurePass123"
$env:ENCRYPTION_SALT = "1a2b3c4d5e6f7g8h"

# Build project
mvn clean install

# Run tests
mvn test

# View database
mysql -u root -p governance < query.sql
```

---

## Flow Summary

```
1. Client → API Request (HTTP)
2. Controller → Validate & Route
3. Service → Apply Business Logic
   ├─ Encryption/Decryption
   └─ Auto-Derive Status
4. Mapper → Entity ↔ DTO Conversion
5. Repository → Database Access
6. Converter → Transparent Encryption/Decryption
7. Envers → Audit Trail Recording
8. Database → Persistent Storage
9. Response → Client (JSON)
```

