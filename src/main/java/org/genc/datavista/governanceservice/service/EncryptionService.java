package org.genc.datavista.governanceservice.service;

import org.springframework.security.crypto.encrypt.TextEncryptor;
import org.springframework.stereotype.Service;

/**
 * Service for encrypting and decrypting sensitive data.
 * 
 * Usage:
 * - Inject this service into repositories, DTOs, or service layers
 * - Call encrypt() before storing sensitive data
 * - Call decrypt() when retrieving sensitive data
 */
@Service
public class EncryptionService {

    private final TextEncryptor textEncryptor;

    public EncryptionService(TextEncryptor textEncryptor) {
        this.textEncryptor = textEncryptor;
    }

    /**
     * Encrypts the given plaintext string using AES 256-bit encryption.
     * 
     * @param plaintext The sensitive data to encrypt
     * @return Encrypted string that can be safely stored in the database
     */
    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return plaintext;
        }
        return textEncryptor.encrypt(plaintext);
    }

    /**
     * Decrypts an encrypted string back to plaintext.
     * 
     * @param encryptedText The encrypted data from the database
     * @return Original plaintext string
     */
    public String decrypt(String encryptedText) {
        if (encryptedText == null || encryptedText.isEmpty()) {
            return encryptedText;
        }
        return textEncryptor.decrypt(encryptedText);
    }
}
