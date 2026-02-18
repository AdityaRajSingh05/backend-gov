## Spring Security Crypto Implementation Guide

### What is Spring Security Crypto?

Spring Security Crypto provides **AES 256-bit encryption** for sensitive data at rest. It's much more secure than masking because:

| Aspect | Masking | Encryption |
|--------|---------|-----------|
| **Data Visibility** | Shows partial data (e.g., XXX-XX-1234) | Completely unreadable without key |
| **Reversibility** | Cannot retrieve original | Can be decrypted with correct key |
| **Security** | Low - patterns visible | High - AES 256-bit standard |
| **Use Case** | UI display only | Sensitive data protection |

---

## How Encryption Works in Your Project

### 1. **Configuration (EncryptionConfig.java)**
- Reads `encryption.password` and `encryption.salt` from environment variables
- Creates a Spring Bean `TextEncryptor` using AES 256-bit encryption
- Makes encryption available application-wide

### 2. **Service Layer (EncryptionService.java)**
- `encrypt(String plaintext)` → Encrypts data before storing
- `decrypt(String ciphertext)` → Decrypts data after retrieval
- Can be injected into any service/repository

### 3. **Automatic Encryption (EncryptedStringConverter.java)**
- JPA AttributeConverter handles encryption/decryption transparently
- When saving: plaintext → encrypted
- When loading: encrypted → plaintext
- Use: `@Convert(converter = EncryptedStringConverter.class)` on entity fields

### 4. **Entity Updates**
- **Dataset**: `encryptedSourceDetails` field (was `isMasked`)
- **ComplianceReview**: `encryptedComplianceNotes` field (was `maskingApplied`)

---

## Setup Instructions

### Step 1: Generate Encryption Keys
```bash
# Generate a random hex salt (8 bytes = 16 hex chars)
openssl rand -hex 8
# Output example: 1a2b3c4d5e6f7g8h
```

### Step 2: Set Environment Variables
**Windows PowerShell:**
```powershell
$env:ENCRYPTION_PASSWORD = "YourVeryStrongPasswordHere"
$env:ENCRYPTION_SALT = "1a2b3c4d5e6f7g8h"
```

**Linux/Mac:**
```bash
export ENCRYPTION_PASSWORD="YourVeryStrongPasswordHere"
export ENCRYPTION_SALT="1a2b3c4d5e6f7g8h"
```

**Or in application.properties (for dev only):**
```properties
encryption.password=YourVeryStrongPasswordHere
encryption.salt=1a2b3c4d5e6f7g8h
```

### Step 3: Update Database Schema
```sql
-- Drop old columns
ALTER TABLE datasets DROP COLUMN is_masked;
ALTER TABLE compliance_reviews DROP COLUMN masking_applied;

-- Add new encrypted columns (created automatically by Hibernate)
-- No manual SQL needed if you set: spring.jpa.hibernate.ddl-auto=update
```

---

## Usage Examples

### Example 1: Using in Service
```java
@Service
public class DatasetService {
    
    private final DatasetRepository repository;
    private final EncryptionService encryptionService;
    
    public DatasetService(DatasetRepository repo, EncryptionService encryption) {
        this.repository = repo;
        this.encryptionService = encryption;
    }
    
    public Dataset createDataset(DatasetRequestDTO dto) {
        Dataset dataset = new Dataset();
        dataset.setName(dto.getName());
        // Manual encryption if needed
        dataset.setEncryptedSourceDetails(
            encryptionService.encrypt(dto.getSourceDetails())
        );
        return repository.save(dataset);
    }
    
    public DatasetResponseDTO getDataset(Long id) {
        Dataset dataset = repository.findById(id).orElseThrow();
        // Automatic decryption from converter
        String decryptedSource = dataset.getEncryptedSourceDetails();
        return new DatasetResponseDTO(dataset, decryptedSource);
    }
}
```

### Example 2: Automatic Encryption Flow
```java
// When saving to database:
Dataset dataset = new Dataset();
dataset.setEncryptedSourceDetails("Sensitive DB Connection String");
datasetRepository.save(dataset);
// Converter automatically calls: encryptionService.encrypt()
// Stored as: "3d5f2c8a..." (encrypted)

// When retrieving from database:
Dataset loaded = datasetRepository.findById(1L).get();
String details = loaded.getEncryptedSourceDetails(); 
// Converter automatically calls: encryptionService.decrypt()
// Retrieved as: "Sensitive DB Connection String" (decrypted)
```

### Example 3: Direct Service Usage
```java
public class ComplianceReviewService {
    
    private final EncryptionService encryptionService;
    
    public void validateComplianceNotes(String notes) {
        String encrypted = encryptionService.encrypt(notes);
        String decrypted = encryptionService.decrypt(encrypted);
        assert notes.equals(decrypted); // True!
    }
}
```

---

## Security Best Practices

### DO:
✅ Store encryption key in environment variables  
✅ Generate random salt at least 8 bytes  
✅ Use different passwords per environment (dev/staging/prod)  
✅ Rotate encryption keys periodically  
✅ Log only metadata, never encrypted values  

### DON'T:
❌ Hardcode credentials in source code  
❌ Commit secrets to Git repository  
❌ Use same encryption key for all environments  
❌ Share encryption keys in emails/Slack  
❌ Log encrypted values to files  

---

## Comparison: Old vs New

**BEFORE (Masking):**
```
Database: phone = "XXX-XX-1234"  ← Partial data visible
Display: "XXX-XX-1234"            ← User sees masked version
Reality: Original already lost    ← Cannot retrieve
```

**AFTER (Encryption):**
```
Database: phone = "3d5f2c8a9b1e..." ← Completely encrypted
Decrypt:  "555-66-1234"             ← Full data retrieved
Reality:  Only with ENCRYPTION_PASSWORD can decrypt
```

---

## Testing Encryption

```java
@SpringBootTest
public class EncryptionServiceTest {
    
    @Autowired
    private EncryptionService encryptionService;
    
    @Test
    public void testEncryptDecrypt() {
        String original = "Sensitive Data";
        String encrypted = encryptionService.encrypt(original);
        
        assertNotEquals(original, encrypted); // Different
        
        String decrypted = encryptionService.decrypt(encrypted);
        assertEquals(original, decrypted);    // Same as original
    }
    
    @Test
    public void testMultipleEncryptions() {
        String data = "test";
        String enc1 = encryptionService.encrypt(data);
        String enc2 = encryptionService.encrypt(data);
        
        assertNotEquals(enc1, enc2); // Different each time (due to salt)
        assertEquals(data, encryptionService.decrypt(enc1));
        assertEquals(data, encryptionService.decrypt(enc2));
    }
}
```

---

## Troubleshooting

| Issue | Cause | Solution |
|-------|-------|----------|
| "BadPaddingException" | Wrong password/salt | Verify environment variables |
| "InvalidKeyException" | Salt too short | Use 16+ hex characters |
| "IllegalArgumentException" | Null plaintext | Check for null before encrypt |
| EncryptionService not injected | Missing @Service | Verify EncryptionService has @Service |

---

## Next Steps

1. ✅ Implemented encryption infrastructure
2. ⚠️ Generate and set ENCRYPTION_PASSWORD & ENCRYPTION_SALT
3. ⚠️ Update DTOs to handle encrypted fields
4. ⚠️ Update Mappers to handle conversion
5. ⚠️ Create database migration script
6. ⚠️ Update Controllers to use new fields

