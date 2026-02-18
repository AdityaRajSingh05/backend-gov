package org.genc.datavista.governanceservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.security.crypto.encrypt.TextEncryptor;

/**
 * Configuration class for encryption/decryption setup using Spring Security Crypto.
 * 
 * The encryption password and salt are retrieved from environment variables for security.
 * DO NOT hardcode credentials in source code.
 */
@Configuration
public class EncryptionConfig {

    @Value("${encryption.password}")
    private String encryptionPassword;

    @Value("${encryption.salt}")
    private String encryptionSalt;

    /**
     * Creates a TextEncryptor bean using AES 256-bit encryption.
     * 
     * @return TextEncryptor instance for encrypting/decrypting sensitive data
     */
    @Bean
    public TextEncryptor textEncryptor() {
        return Encryptors.text(encryptionPassword, encryptionSalt);
    }
}
