## Visual Diagrams: Spring Security Crypto Implementation

---

## 1. Application Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    CLIENT / UI LAYER                         │
│  (Sends/Receives plaintext through REST API)                │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│               SPRING BOOT APPLICATION                        │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│  ┌──────────────────┐         ┌───────────────────────┐    │
│  │ REST Controller  │         │ EncryptionService    │    │
│  │                  │────┐    │ ──────────────────── │    │
│  │ @PostMapping     │    │    │ +encrypt(String)    │    │
│  │ @GetMapping      │    │    │ +decrypt(String)    │    │
│  └──────────────────┘    │    └──────┬──────────────┘    │
│                          │           ▲                    │
│  ┌──────────────────┐    │           │                    │
│  │  Business        │    └──────────►┤                    │
│  │  Service Layer   │                │                    │
│  │                  │                │                    │
│  │ DatasetService   │           @Autowired              │
│  │                  │                │                    │
│  └────────┬─────────┘                │                    │
│           │                          │                    │
│           ▼                          │                    │
│  ┌──────────────────┐                │                    │
│  │ Repository       │                │                    │
│  │ (JPA)            │                │                    │
│  └─────────┬────────┘                │                    │
│            │                          │                    │
│            ▼                          ▼                    │
│  ┌──────────────────────────────────────────────┐        │
│  │       JPA Converter Layer                     │        │
│  │  EncryptedStringConverter @Converter          │        │
│  │  ┌─────────────────────────────────────────┐ │        │
│  │  │ convertToDatabaseColumn()                │ │        │
│  │  │ ─────────────────────────────────────── │ │        │
│  │  │ Calls: EncryptionService.encrypt()      │ │        │
│  │  └─────────────────────────────────────────┘ │        │
│  │  ┌─────────────────────────────────────────┐ │        │
│  │  │ convertToEntityAttribute()               │ │        │
│  │  │ ─────────────────────────────────────── │ │        │
│  │  │ Calls: EncryptionService.decrypt()      │ │        │
│  │  └─────────────────────────────────────────┘ │        │
│  └─────────────────┬──────────────────────────────┘        │
│                    │                                       │
│  ┌─────────────────┴──────────────────────────────┐        │
│  │      Spring Security Crypto Layer              │        │
│  │  ┌──────────────────────────────────────────┐ │        │
│  │  │ TextEncryptor Bean                       │ │        │
│  │  │ (from EncryptionConfig @Bean)            │ │        │
│  │  │                                          │ │        │
│  │  │ Uses: Encryptors.text(password, salt)   │ │        │
│  │  │ Algorithm: AES 256-bit                  │ │        │
│  │  └──────────────────────────────────────────┘ │        │
│  │                                               │        │
│  │  Environment Variables:                      │        │
│  │  - ENCRYPTION_PASSWORD                       │        │
│  │  - ENCRYPTION_SALT                           │        │
│  └───────────────────────────────────────────────┘        │
│                                                              │
└─────────────────────────────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│                    DATABASE LAYER                           │
│                                                              │
│  Table: datasets                                            │
│  ┌─────────────────────────────────────────────┐           │
│  │ id | name | encrypted_source_details | ... │           │
│  ├─────────────────────────────────────────────┤           │
│  │ 1  | DS1  | 3d5f2c8a9b1e7f4c8d2a... | ... │           │
│  │ 2  | DS2  | 4e6g3d9c2a1f8h5e9j3b... | ... │           │
│  └─────────────────────────────────────────────┘           │
│                                                              │
└─────────────────────────────────────────────────────────────┘
```

---

## 2. Data Encryption Flow (Save)

```
START: User sends POST /api/datasets
│
│  {"name": "MyDataset", "sourceDetails": "password123"}
│
├─────────────────────────────────────────────────────────┐
│ DatasetController.createDataset()                       │
│ ↓                                                       │
│ Receives: DatasetRequestDTO                            │
│   - name: "MyDataset"                                  │
│   - sourceDetails: "password123"                       │
└─────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ DatasetService.create()                                │
│ ↓                                                       │
│ Creates Dataset object:                                │
│   - name = "MyDataset"                                 │
│   - encryptedSourceDetails = "password123" (plaintext) │
└─────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ repository.save(dataset)                               │
│ ↓                                                       │
│ JPA calls Hibernate                                    │
└─────────────────────────────────────────────────────────┘
│
├──────────────────────────────────────────────────────────┐
│ EncryptedStringConverter TRIGGERED                      │
│ ↓                                                        │
│ convertToDatabaseColumn(String attribute)               │
│   Input: "password123" (plaintext)                      │
│                                                         │
│ ┌─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─┐          │
│ │  Calls: encryptionService.encrypt()        │          │
│ │                                            │          │
│ │  Looks up: TextEncryptor bean              │          │
│ │  Input Password: "YourSecurePassword"      │          │
│ │  Input Salt: "1a2b3c4d5e6f7g8h"            │          │
│ │                                            │          │
│ │  AES 256-bit Encryption Process:           │          │
│ │  ┌────────────────────────────────────┐   │          │
│ │  │ Plaintext: "password123"           │   │          │
│ │  │ + Password: "YourSecurePassword"   │   │          │
│ │  │ + Salt: "1a2b3c4d5e6f7g8h"         │   │          │
│ │  │ + 256-bit AES cipher               │   │          │
│ │  │ = Ciphertext: "3d5f2c8a9b1e7f..." │   │          │
│ │  └────────────────────────────────────┘   │          │
│ │                                            │          │
│ │  Output: "3d5f2c8a9b1e7f4c8d2a1b3c5e6f" │          │
│ └─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─┘          │
│                                                         │
│ Returns: "3d5f2c8a9b1e7f4c8d2a1b3c5e6f"  (ENCRYPTED)  │
└──────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ Hibernate INSERT Statement                             │
│ ↓                                                       │
│ INSERT INTO datasets (name, encrypted_source_details)  │
│ VALUES ('MyDataset', '3d5f2c8a9b1e7f4c8d2a1b3c5e6f') │
└─────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ Database Stores                                         │
│ ↓                                                       │
│ Table datasets:                                        │
│ [id=1, name="MyDataset",                               │
│  encrypted_source_details="3d5f2c8a9b1e7f4c8d2a..."] │
│                                                        │
│ ✓ DATA PROTECTED! Cannot read without password        │
└─────────────────────────────────────────────────────────┘
│
└─ END: Response to client { "id": 1, "status": "saved" }
```

---

## 3. Data Decryption Flow (Retrieve)

```
START: User sends GET /api/datasets/1
│
├─────────────────────────────────────────────────────────┐
│ DatasetController.getDataset(1)                        │
│ ↓                                                       │
│ Calls: service.getDataset(1)                           │
└─────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ DatasetService.getDataset(1)                           │
│ ↓                                                       │
│ Calls: repository.findById(1)                          │
└─────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ Database Query                                         │
│ ↓                                                       │
│ SELECT * FROM datasets WHERE id = 1                    │
│ ↓                                                       │
│ Returns from DB:                                       │
│ {                                                      │
│   "id": 1,                                            │
│   "name": "MyDataset",                                │
│   "encrypted_source_details":                         │
│   "3d5f2c8a9b1e7f4c8d2a1b3c5e6f..." (ENCRYPTED)  │
│ }                                                      │
└─────────────────────────────────────────────────────────┘
│
├──────────────────────────────────────────────────────────┐
│ EncryptedStringConverter TRIGGERED (Loading)            │
│ ↓                                                        │
│ convertToEntityAttribute(String dbData)                 │
│   Input: "3d5f2c8a9b1e7f4c8d2a1b3c5e6f..." (ENCRYPTED) │
│                                                         │
│ ┌─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─┐          │
│ │  Calls: encryptionService.decrypt()        │          │
│ │                                            │          │
│ │  Looks up: TextEncryptor bean              │          │
│ │  (Uses SAME Password & Salt)               │          │
│ │                                            │          │
│ │  AES 256-bit Decryption Process:           │          │
│ │  ┌────────────────────────────────────┐   │          │
│ │  │ Ciphertext: "3d5f2c8a9b1e7f..."  │   │          │
│ │  │ + Password: "YourSecurePassword"   │   │          │
│ │  │ + Salt: "1a2b3c4d5e6f7g8h"         │   │          │
│ │  │ - AES 256-bit decipher             │   │          │
│ │  │ = Plaintext: "password123"         │   │          │
│ │  └────────────────────────────────────┘   │          │
│ │                                            │          │
│ │  Output: "password123" (PLAINTEXT)        │          │
│ └─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─┘          │
│                                                         │
│ Returns: "password123"  (DECRYPTED)                    │
└──────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ Entity Object Created                                  │
│ ↓                                                       │
│ Dataset object:                                        │
│   - id: 1                                              │
│   - name: "MyDataset"                                 │
│   - encryptedSourceDetails: "password123" (DECRYPTED) │
└─────────────────────────────────────────────────────────┘
│
├─────────────────────────────────────────────────────────┐
│ Return to Controller                                   │
│ ↓                                                       │
│ Creates DTO from entity                               │
│ DatasetResponseDTO:                                   │
│   - id: 1                                              │
│   - name: "MyDataset"                                 │
│   - sourceDetails: "password123"                      │
└─────────────────────────────────────────────────────────┘
│
└─ END: Response to client as JSON
   {
     "id": 1,
     "name": "MyDataset",
     "sourceDetails": "password123"  ✓ RECOVERED!
   }
```

---

## 4. Component Interaction Diagram

```
┌─────────────────┐
│ REST Request    │
│ (JSON)          │
└────────┬────────┘
         │
         ▼
    ┌──────────────────┐
    │ Controller       │─────► Parse DTO
    │ @PostMapping     │
    └────────┬─────────┘
             │
             ▼
    ┌──────────────────┐
    │ Service          │──┐
    │ DatasetService   │  │
    └──────────────────┘  │
                          │
                          ▼
                    ┌──────────────────┐
                    │ Entity Object    │
                    │ dataset.set...() │
                    └────────┬─────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ Repository.save()        │──┐
                    │ (JPA/Hibernate)          │  │
                    └──────────────────────────┘  │
                                                  │
                             ┌────────────────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ EncryptedStringConverter │ ◄─ @Convert
                    │ .convertToDatabaseColumn │
                    └────────┬─────────────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ EncryptionService        │
                    │ .encrypt()               │
                    └────────┬─────────────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ TextEncryptor Bean       │ ◄─ @Bean
                    │ (from EncryptionConfig)  │
                    │                          │
                    │ Uses:                    │
                    │ - ENCRYPTION_PASSWORD    │
                    │ - ENCRYPTION_SALT        │
                    └────────┬─────────────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ Spring Security Crypto   │
                    │ Encryptors.text()        │
                    │ (AES 256-bit)            │
                    └────────┬─────────────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ Encrypted String         │
                    │ "3d5f2c8a9b1e7f..."      │
                    └────────┬─────────────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ Hibernate INSERT SQL     │
                    │ Prepares Statement       │
                    └────────┬─────────────────┘
                             │
                             ▼
                    ┌──────────────────────────┐
                    │ Database                 │
                    │ Stores Encrypted Value   │
                    └──────────────────────────┘
```

---

## 5. Encryption Process (Cryptographic)

```
Input Plaintext: "password123"
                      │
                      ▼
        ┌─────────────────────────┐
        │  Step 1: Derive Key     │
        │ ─────────────────────── │
        │ Password+Salt + PBKDF2  │
        │ → 256-bit Key           │
        │                         │
        │ Password: "YourSecure.."│
        │ Salt: "1a2b3c4d5e6f..." │
        └────────────┬────────────┘
                     │
                     ▼
        ┌─────────────────────────┐
        │  Step 2: Generate IV    │
        │ ─────────────────────── │
        │ Random Initialization   │
        │ Vector (128-bit)        │
        └────────────┬────────────┘
                     │
                     ▼
        ┌──────────────────────────┐
        │  Step 3: Encrypt         │
        │ ────────────────────────  │
        │ AES-256-CBC Mode         │
        │                          │
        │ Plaintext: "password..." │
        │ Key: (256-bit derived)   │
        │ IV: (128-bit random)     │
        │                          │
        │ → Ciphertext: 32 bytes   │
        └────────────┬─────────────┘
                     │
                     ▼
        ┌──────────────────────────┐
        │  Step 4: Hex-Encode      │
        │ ────────────────────────  │
        │ Convert to hex string    │
        │ for database storage     │
        └────────────┬─────────────┘
                     │
                     ▼
Output Ciphertext: "3d5f2c8a9b1e7f4c8d2a1b3c5e6f7a9bcd..."
```

---

## 6. Security Layers

```
┌───────────────────────────────────────────────────────┐
│           Client Application / Browser                │
│  (Plaintext visible to user - this is okay)          │
├───────────────────────────────────────────────────────┤
│                                                       │
│  LAYER 1: HTTPS/TLS Encryption (In-Transit)          │
│  └─ Encrypts data flowing over network               │
│     Your API ↔ Client uses SSL/TLS                   │
│                                                       │
│  LAYER 2: Spring Boot Application                    │
│  └─ Application processes plaintext                  │
│     (This is necessary for logic)                    │
│                                                       │
│  LAYER 3: At-Rest Encryption (What we added!)       │
│  └─ EncryptionService encrypts before DB storage    │
│     Spring Security Crypto: AES 256-bit              │
│                                                       │
│  ┌─────────────────────────────────────────────┐    │
│  │ Database: ENCRYPTED STORAGE                │    │
│  │ "3d5f2c8a9b1e7f4c8d2a1b3c5e6f7a9b..."     │    │
│  │ (Unreadable without ENCRYPTION_PASSWORD)   │    │
│  └─────────────────────────────────────────────┘    │
│                                                       │
│  LAYER 4: Database-Level Encryption (Optional)       │
│  └─ Additional layer (e.g., MySQL Transparent Data  │
│     Encryption, SQL Server TDE)                     │
│                                                       │
└───────────────────────────────────────────────────────┘

Defense in Depth:
If one layer is compromised:
- HTTPS compromised: At-rest encryption still protects DB
- At-rest compromised: Database encryption still protects
- Multiple encrypted layers = Maximum security
```

---

## 7. Configuration Loading Process

```
Application Start
    │
    ▼
┌─────────────────────────────────────────┐
│ Spring Boot Configuration Processor      │
├─────────────────────────────────────────┤
│                                         │
│ Reads: application.properties           │
│ ┌─────────────────────────────────────┐ │
│ │ encryption.password=               │ │
│ │   ${ENCRYPTION_PASSWORD:changeme}  │ │
│ │                                     │ │
│ │ encryption.salt=                   │ │
│ │   ${ENCRYPTION_SALT:12345678}      │ │
│ └─────────────────────────────────────┘ │
│                                         │
│ Resolves: Environment Variables        │
│ ┌─────────────────────────────────────┐ │
│ │ ENCRYPTION_PASSWORD=                │ │
│ │ "YourSecurePassword2024!"          │ │
│ │                                     │ │
│ │ ENCRYPTION_SALT=                   │ │
│ │ "1a2b3c4d5e6f7g8h"                │ │
│ └─────────────────────────────────────┘ │
│                                         │
│ OR Falls back to defaults (if not set) │
│                                         │
└────────────┬────────────────────────────┘
             │
             ▼
    ┌─────────────────────────┐
    │ @Value Injection        │
    │ in EncryptionConfig     │
    │                         │
    │ @Value("${}...")        │
    │ private String password;│
    │                         │
    │ @Value("${}...")        │
    │ private String salt;    │
    └────────────┬────────────┘
                 │
                 ▼
    ┌─────────────────────────────────┐
    │ @Bean TextEncryptor()           │
    │ Created with:                   │
    │ - password from @Value          │
    │ - salt from @Value              │
    │                                 │
    │ Returns:                        │
    │ Encryptors.text(password, salt) │
    └────────────┬────────────────────┘
                 │
                 ▼
    ┌──────────────────────────┐
    │ Bean available in         │
    │ Spring Container          │
    │                           │
    │ @Autowired TextEncryptor │
    │ works everywhere          │
    └──────────────────────────┘
```

---

## 8. Error Flow (Wrong Password)

```
Attempt to Decrypt with Wrong Password
    │
    ├─ Encrypted Data: "3d5f2c8a..."
    ├─ TextEncryptor: Encryptors.text("wrongpassword", salt)
    │
    ▼
┌─────────────────────────────────────┐
│ Decryption Attempt                  │
│ textEncryptor.decrypt(ciphertext)   │
└────────────┬──────────────────────┘
             │
             ▼
    ┌──────────────────────────────┐
    │ Cryptographic Verification   │
    │ ──────────────────────────── │
    │ Check if decrypted padding is│
    │ valid (PKCS#5 padding)       │
    │                              │
    │ Result: INVALID!             │
    │ (Wrong password → wrong key) │
    └────────────┬─────────────────┘
                 │
                 ▼ 
    ┌──────────────────────────────┐
    │ throw BadPaddingException    │
    │ (or similar error)           │
    └────────────┬─────────────────┘
                 │
                 ▼
    ┌──────────────────────────────┐
    │ Wraps in IllegalArgument     │
    │ Exception                    │
    └────────────┬─────────────────┘
                 │
                 ▼
    ┌──────────────────────────────┐
    │ Application Error Logging    │
    │ ──────────────────────────── │
    │ logger.error()               │
    │ "Error decrypting data"      │
    └────────────┬─────────────────┘
                 │
                 ▼
    ┌──────────────────────────────┐
    │ User Error Handling          │
    │ ──────────────────────────── │
    │ @ExceptionHandler            │
    │ Catch & return 500 error     │
    │                              │
    │ OR:                          │
    │                              │
    │ Throw DataIntegrityException │
    │ Throw DataProcessingException│
    └──────────────────────────────┘

✓ Design: Wrong password CANNOT decrypt old data
  (Protects against unauthorized access)
```

---

## 9. Data Flow Summary (High Level)

```
                                                  
  ┌─────────────────────────────────────────┐    
  │         USER / CLIENT                   │    
  │    Sends/Receives Plaintext             │    
  └──────────────┬──────────────────────────┘    
                 │                               
                 │ JSON (plaintext)              
                 │                               
                 ▼                               
  ┌──────────────────────────────────────────┐   
  │ SPRING APPLICATION                       │   
  │ - Controllers                            │   
  │ - Services                               │   
  │ - Entities                               │   
  └──────────┬───────────────────────────────┘   
             │                                   
             │ Entity object                     
             │ (plaintext)                       
             │                                   
             ▼                                   
  ┌──────────────────────────────────────────┐   
  │ JPA CONVERTER                            │   
  │ Automatic Encryption/Decryption          │   
  └──────────┬───────────────────────────────┘   
             │                                   
             ├─────────────────────────┐        
             │                         │        
        SAVING                    LOADING       
             │                         │        
             ▼                         ▼        
          Encrypt                   Decrypt     
             │                         │        
             ▼                         ▼        
  ┌──────────────────────────────────────────┐   
  │ DATABASE                                 │   
  │ encrypted_source_details =               │   
  │   "3d5f2c8a9b1e7f4c..."                  │   
  │ (Unreadable, Secure)                     │   
  └──────────────────────────────────────────┘   
```

