## 🎯 Spring Security Crypto - Reference Card

### Architecture Overview
```
┌─────────────────────────────────────────────────┐
│         Your Application                        │
├─────────────────────────────────────────────────┤
│                                                 │
│  Service Layer:                                 │
│  ├─ EncryptionService (inject & use)            │
│  └─ DatasetService, ComplianceReviewService     │
│                                                 │
│  Repository Layer:                              │
│  └─ Uses JPA                                    │
│                                                 │
│  JPA Converter:                                 │
│  └─ EncryptedStringConverter (auto-encrypt)     │
│                                                 │
│  Spring Config:                                 │
│  └─ EncryptionConfig (@Bean TextEncryptor)      │
│                                                 │
│  Environment:                                   │
│  └─ ENCRYPTION_PASSWORD, ENCRYPTION_SALT       │
│                                                 │
│  Database:                                      │
│  └─ encrypted_source_details (stored encrypted) │
│                                                 │
└─────────────────────────────────────────────────┘
```

---

### Class Locations

```
src/main/java/org/genc/datavista/governanceservice/
│
├── config/
│   └── EncryptionConfig.java          ← Spring @Bean
│
├── service/
│   └── EncryptionService.java         ← Encryption logic
│
├── converter/
│   └── EncryptedStringConverter.java   ← JPA @Converter
│
├── entity/
│   ├── Dataset.java                   ← Updated (encrypted field)
│   └── ComplianceReview.java           ← Updated (encrypted field)
│
└── example/
    └── TextEncryptorExample.java       ← Demo code
```

---

### Quick Reference

#### 1. Entity Definition
```java
@Entity
public class MyEntity {
    
    // Automatically encrypted/decrypted
    @Column(name = "encrypted_field")
    @Convert(converter = EncryptedStringConverter.class)
    private String sensitiveData;
}
```

#### 2. Service Usage
```java
@Autowired
private EncryptionService encryptionService;

// Manual encryption if needed
String encrypted = encryptionService.encrypt("data");
String decrypted = encryptionService.decrypt(encrypted);
```

#### 3. Configuration
```properties
encryption.password=${ENCRYPTION_PASSWORD:dev_password}
encryption.salt=${ENCRYPTION_SALT:dev_salt_8bytes}
```

#### 4. Environment Setup
```bash
# Linux/Mac
export ENCRYPTION_PASSWORD="YourPassword"
export ENCRYPTION_SALT="1a2b3c4d5e6f7g8h"

# Windows PowerShell
$env:ENCRYPTION_PASSWORD = "YourPassword"
$env:ENCRYPTION_SALT = "1a2b3c4d5e6f7g8h"
```

---

### Data Flow: Save & Retrieve

```
SAVE:
User Input
    ↓
Service: dataset.setEncryptedSourceDetails("secret")
    ↓
JPA Save: repository.save(dataset)
    ↓
EncryptedStringConverter.convertToDatabaseColumn()
    ↓
EncryptionService.encrypt("secret")
    ↓
Returns: "3d5f2c8a..." (encrypted)
    ↓
Database stores: "3d5f2c8a..."

────────────────────────────────────

RETRIEVE:
Database Query: SELECT * FROM table
    ↓
Loads: "3d5f2c8a..."
    ↓
EncryptedStringConverter.convertToEntityAttribute()
    ↓
EncryptionService.decrypt("3d5f2c8a...")
    ↓
Returns: "secret" (plaintext)
    ↓
Application uses: dataset.getEncryptedSourceDetails() → "secret"
```

---

### Security Checklist

```
✓ Use AES 256-bit (done via Spring Security)
✓ Generate random salt (8+ bytes, hex-encoded)
✓ Store password in environment variable
✓ Store salt in environment variable
✓ Different credentials per environment (dev/staging/prod)
✓ Never log encrypted values
✓ Never commit secrets to Git
✓ Rotate credentials periodically (re-encrypt data)
✓ Backup ENCRYPTION_PASSWORD securely
✓ Use HTTPS for API transmission
```

---

### Common Patterns

#### Pattern 1: Transparent Encryption (Recommended)
```java
// Entity field with converter
@Convert(converter = EncryptedStringConverter.class)
private String sensitiveField;

// Usage - automatic!
dataset.setSensitiveField("plaintext");
save(dataset);  // Auto-encrypted to database
load(dataset);  // Auto-decrypted from database
```

#### Pattern 2: Explicit Service Usage
```java
// When you need manual control
@Service
public class MyService {
    @Autowired private EncryptionService encryptionService;
    
    public String protectData(String plaintext) {
        return encryptionService.encrypt(plaintext);
    }
}
```

#### Pattern 3: Conditional Encryption
```java
@Entity
public class MyEntity {
    @Column
    private Boolean requiresEncryption;
    
    @Column
    @Convert(converter = EncryptedStringConverter.class)
    private String optionallyEncrypted;
}
```

---

### Error Handling

```java
@Service
public class RobustEncryptionService {
    
    private final EncryptionService encryptionService;
    
    public String encryptSafely(String plaintext) {
        try {
            if (plaintext == null || plaintext.isEmpty()) {
                return plaintext;  // Return as-is for empty
            }
            return encryptionService.encrypt(plaintext);
        } catch (IllegalArgumentException e) {
            logger.error("Encryption failed", e);
            throw new DataProcessingException("Cannot encrypt data", e);
        }
    }
    
    public String decryptSafely(String ciphertext) {
        try {
            if (ciphertext == null || ciphertext.isEmpty()) {
                return ciphertext;
            }
            return encryptionService.decrypt(ciphertext);
        } catch (IllegalArgumentException e) {
            logger.error("Decryption failed", e);
            throw new DataProcessingException("Cannot decrypt data", e);
        }
    }
}
```

---

### Testing Template

```java
@SpringBootTest
public class EncryptionTests {
    
    @Autowired private EncryptionService encryptionService;
    @Autowired private DatasetRepository repository;
    
    @Test
    public void testEncryptionRoundTrip() {
        String original = "SensitiveData123";
        String encrypted = encryptionService.encrypt(original);
        String decrypted = encryptionService.decrypt(encrypted);
        
        assertEquals(original, decrypted);
        assertNotEquals(original, encrypted);
    }
    
    @Test
    public void testEntityEncryption() {
        Dataset dataset = new Dataset();
        dataset.setName("Test");
        dataset.setEncryptedSourceDetails("Secret123");
        
        repository.save(dataset);
        
        Dataset loaded = repository.findById(dataset.getId()).get();
        assertEquals("Secret123", loaded.getEncryptedSourceDetails());
    }
    
    @Test
    public void testWrongKeyFailure() {
        TextEncryptor wrongEncryptor = 
            Encryptors.text("wrongpass", "wrongsalt");
        
        String encrypted = encryptionService.encrypt("data");
        
        assertThrows(
            IllegalArgumentException.class,
            () -> wrongEncryptor.decrypt(encrypted)
        );
    }
}
```

---

### Dependency Stack

```
Your Application
    ↓
EncryptionService (custom)
    ↓
TextEncryptor Bean (from Spring)
    ↓
org.springframework.security.crypto (v7.0.2)
    ↓
Java Cryptography Extension (JCE) - Built-in
    ↓
AES 256-bit Encryption (standard)
```

---

### Database Impact

```sql
-- Before (Masking)
CREATE TABLE datasets (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100),
    is_masked BOOLEAN,
    source_type VARCHAR(50)
);

-- After (Encryption)
CREATE TABLE datasets (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100),
    encrypted_source_details VARCHAR(1000),  -- Larger (encrypted)
    source_type VARCHAR(50)
);
```

**Size Note:** Encrypted data is 20-30% larger than plaintext.

---

### Performance Metrics

```
Scenario: 1000 operations/second

WITHOUT Encryption:
└─ ~1000 ops/sec, minimal CPU

WITH Encryption:
├─ ~500-800 ops/sec (2x slower)
├─ ~10-50% CPU increase
└─ Usually imperceptible (< 100ms latency increase)

Typical Impact:
─ API response: 50ms → 51ms (not noticeable)
─ Batch job: 1000ms → 1500ms (acceptable trade-off for security)
```

---

### File Checklist

```
✓ pom.xml                           - Added spring-security-crypto
✓ src/.../config/EncryptionConfig   - Spring @Bean
✓ src/.../service/EncryptionService - Encryption logic
✓ src/.../converter/EncryptedString - JPA converter
✓ src/.../entity/Dataset            - Updated with encrypted field
✓ src/.../entity/ComplianceReview   - Updated with encrypted field
✓ application.properties            - Encryption config
✓ ENCRYPTION_GUIDE.md               - Complete guide
✓ QUICK_START.md                    - Fast setup
✓ IMPLEMENTATION_SUMMARY.md         - What changed
✓ MASKING_VS_ENCRYPTION.md          - Comparison
```

---

### Critical Commands

```bash
# Generate salt
openssl rand -hex 8

# Set env vars (PowerShell)
$env:ENCRYPTION_PASSWORD = "value"
$env:ENCRYPTION_SALT = "value"

# Build project
mvn clean install

# Run application
mvn spring-boot:run

# Test encryption
mvn test -Dtest=EncryptionServiceTest

# View database
SELECT encrypted_source_details FROM datasets;
```

---

### Decision Tree: When to Use

```
Is data sensitive?
├─ YES: Use ENCRYPTION ✓
│   ├─ Passwords/Tokens → Encrypt
│   ├─ PII Data → Encrypt
│   └─ Database Credentials → Encrypt
│
└─ NO: Consider PURPOSE
    ├─ Display only? → Can use MASKING
    ├─ Need recovery? → Use ENCRYPTION
    └─ In doubt? → Use ENCRYPTION
```

---

### Support Resources

| Issue | Document |
|-------|----------|
| General Questions | QUICK_START.md |
| Detailed Info | ENCRYPTION_GUIDE.md |
| How to Use | IMPLEMENTATION_SUMMARY.md |
| Masking vs Encryption | MASKING_VS_ENCRYPTION.md |
| See It Work | TextEncryptorExample.java |
| Setup Issues | QUICK_START.md Troubleshooting |

