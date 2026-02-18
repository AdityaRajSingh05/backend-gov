package org.genc.datavista.governanceservice.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.genc.datavista.governanceservice.service.EncryptionService;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * JPA AttributeConverter that automatically encrypts/decrypts sensitive data.
 * 
 * Usage: Add @Convert(converter = EncryptedStringConverter.class) to entity fields
 * 
 * When saving to DB: plaintext → encrypted
 * When loading from DB: encrypted → plaintext
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    @Autowired
    private EncryptionService encryptionService;

    /**
     * Called before persisting to database.
     * Encrypts the plaintext value.
     */
    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return attribute;
        }
        try {
            return encryptionService.encrypt(attribute);
        } catch (Exception e) {
            throw new IllegalArgumentException("Error encrypting data", e);
        }
    }

    /**
     * Called when loading from database.
     * Decrypts the encrypted value.
     */
    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isEmpty()) {
            return dbData;
        }
        try {
            return encryptionService.decrypt(dbData);
        } catch (Exception e) {
            throw new IllegalArgumentException("Error decrypting data", e);
        }
    }
}
