package vn.uom.shared.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Dùng với {@code @Convert(converter = EncryptedStringConverter.class)} trên trường nhạy cảm.
 * Hibernate tạo converter qua Spring bean container nên FieldCipher được inject.
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {
    private final FieldCipher cipher;

    public EncryptedStringConverter(FieldCipher cipher) {
        this.cipher = cipher;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return cipher.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return cipher.decrypt(dbData);
    }
}
