package com.msp.masking;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AnnotationDataMaskerTest {

    static class UserDto {
        private String id;

        @Mask(type = MaskType.NAME)
        private String name;

        @Mask(type = MaskType.PHONE)
        private String phone;

        @Mask(type = MaskType.EMAIL)
        private String email;

        @Mask(type = MaskType.CARD)
        private String card;

        public UserDto(String id, String name, String phone, String email, String card) {
            this.id = id;
            this.name = name;
            this.phone = phone;
            this.email = email;
            this.card = card;
        }
    }

    record UserRecord(
            String id,
            @Mask(type = MaskType.NAME) String name,
            @Mask(type = MaskType.PHONE) String phone
    ) {}

    @Test
    @DisplayName("Mask class fields with annotations")
    void testMaskClass() {
        UserDto dto = new UserDto("U100", "홍길동", "010-1234-5678", "tester@example.com", "1234-5678-9012-3456");
        Map<String, Object> map = AnnotationDataMasker.toMaskedMap(dto);

        assertEquals("U100", map.get("id")); // unmasked
        assertEquals("홍*동", map.get("name"));
        assertEquals("010-****-5678", map.get("phone"));
        assertEquals("t*****@example.com", map.get("email"));
        assertEquals("1234-****-****-3456", map.get("card"));

        String maskedStr = AnnotationDataMasker.toMaskedString(dto);
        assertTrue(maskedStr.contains("name=홍*동"));
        assertTrue(maskedStr.contains("phone=010-****-5678"));
    }

    @Test
    @DisplayName("Mask Java 21 Record components with annotations")
    void testMaskRecord() {
        UserRecord rec = new UserRecord("REC-1", "이순신", "010-9876-5432");
        Map<String, Object> map = AnnotationDataMasker.toMaskedMap(rec);

        assertEquals("REC-1", map.get("id"));
        assertEquals("이*신", map.get("name"));
        assertEquals("010-****-5432", map.get("phone"));
    }

    static class CustomDto {
        @Mask(type = MaskType.CUSTOM, prefixKeep = 2, suffixKeep = 2, maskChar = '#')
        private final String secret;

        @Mask(type = MaskType.CUSTOM, prefixKeep = 3, suffixKeep = 3, maskChar = '*')
        private final String shortSecret;

        CustomDto(String secret, String shortSecret) {
            this.secret = secret;
            this.shortSecret = shortSecret;
        }
    }

    static class BaseAccount {
        @Mask(type = MaskType.CARD)
        private final String cardNo;

        BaseAccount(String cardNo) {
            this.cardNo = cardNo;
        }
    }

    static class ExtendedAccount extends BaseAccount {
        @Mask(type = MaskType.NAME)
        private final String owner;

        ExtendedAccount(String cardNo, String owner) {
            super(cardNo);
            this.owner = owner;
        }
    }

    record EdgeCaseRecord(
            @Mask(type = MaskType.NAME) String singleCharName,
            @Mask(type = MaskType.NAME) String twoCharName,
            @Mask(type = MaskType.EMAIL) String shortEmail,
            @Mask(type = MaskType.EMAIL) String noAtEmail,
            @Mask(type = MaskType.PHONE) String landlinePhone
    ) {}

    @Test
    @DisplayName("Custom mask keeps configured prefix/suffix and masks entire short strings")
    void testCustomMaskAndShortBoundary() {
        CustomDto dto = new CustomDto("ABCDEFGH", "12345");
        Map<String, Object> map = AnnotationDataMasker.toMaskedMap(dto);

        assertEquals("AB####GH", map.get("secret"));
        assertEquals("*****", map.get("shortSecret"));
    }

    @Test
    @DisplayName("Null target and null annotated fields are handled safely")
    void testNullTargetAndNullFields() {
        assertTrue(AnnotationDataMasker.toMaskedMap(null).isEmpty());
        assertEquals("null", AnnotationDataMasker.toMaskedString(null));

        UserDto dto = new UserDto("U200", null, null, null, null);
        Map<String, Object> map = AnnotationDataMasker.toMaskedMap(dto);
        assertEquals("U200", map.get("id"));
        assertNull(map.get("name"));
        assertNull(map.get("phone"));
        assertNull(map.get("email"));
        assertNull(map.get("card"));
    }

    @Test
    @DisplayName("Boundary inputs for short names, emails, and non-11-digit phones")
    void testBoundaryInputs() {
        EdgeCaseRecord rec = new EdgeCaseRecord("A", "김철", "a@b.com", "not-an-email", "02-123-4567");
        Map<String, Object> map = AnnotationDataMasker.toMaskedMap(rec);

        assertEquals("A", map.get("singleCharName"));
        assertEquals("김*", map.get("twoCharName"));
        assertEquals("a@b.com", map.get("shortEmail"));
        assertEquals("not-an-email", map.get("noAtEmail"));
        assertEquals("02-****4567", map.get("landlinePhone"));
    }

    @Test
    @DisplayName("Superclass inherited fields and space/compact card formats are masked")
    void testSuperclassInheritanceAndCardFormat() {
        ExtendedAccount acc = new ExtendedAccount("1234567890123456", "김철수");
        Map<String, Object> map = AnnotationDataMasker.toMaskedMap(acc);

        assertEquals("김*수", map.get("owner"));
        assertEquals("1234-****-****-3456", map.get("cardNo"));

        String masked = AnnotationDataMasker.toMaskedString(acc);
        assertTrue(masked.startsWith("ExtendedAccount{"));
        assertTrue(masked.contains("cardNo=1234-****-****-3456"));
    }
}
