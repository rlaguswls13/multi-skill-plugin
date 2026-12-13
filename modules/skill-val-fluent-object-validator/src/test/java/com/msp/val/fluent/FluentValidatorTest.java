package com.msp.val.fluent;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class FluentValidatorTest {

    record Address(String city, String zipCode) {
    }

    record LineItem(String sku, int quantity) {
    }

    record OrderForm(String customerName, String email, boolean corporate, String taxId, Address shipping, List<LineItem> items) {
    }

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern ZIP_PATTERN = Pattern.compile("^\\d{5}$");

    private FluentValidator<Address> addressValidator() {
        return FluentValidator.<Address>builder()
                .notBlank("city", Address::city, "City is required")
                .matches("zipCode", Address::zipCode, ZIP_PATTERN, "INVALID_ZIP", "Zip code must be 5 digits")
                .build();
    }

    private FluentValidator<LineItem> itemValidator() {
        return FluentValidator.<LineItem>builder()
                .notBlank("sku", LineItem::sku, "SKU is required")
                .range("quantity", LineItem::quantity, 1, 999, "Quantity must be between 1 and 999")
                .build();
    }

    @Test
    void validObjectPassesAllRulesAndNestedChecks() {
        FluentValidator<OrderForm> validator = FluentValidator.<OrderForm>builder()
                .notBlank("customerName", OrderForm::customerName, "Customer name required")
                .matches("email", OrderForm::email, EMAIL_PATTERN, "INVALID_EMAIL", "Email format invalid")
                .when(OrderForm::corporate, b -> b.notBlank("taxId", OrderForm::taxId, "Tax ID required for corporate orders"))
                .nested("shipping", OrderForm::shipping, addressValidator())
                .nestedEach("items", OrderForm::items, itemValidator())
                .build();

        OrderForm validOrder = new OrderForm(
                "Alice Kim", "alice@example.com", true, "123-45-67890",
                new Address("Seoul", "06236"),
                List.of(new LineItem("SKU-01", 2), new LineItem("SKU-02", 5))
        );

        ValidationResult result = validator.validate(validOrder);
        assertTrue(result.isValid());
        assertFalse(result.hasErrors());
        assertEquals(0, result.errorCount());
        assertEquals("VALID", result.formatSummary());
    }

    @Test
    void collectAllModeAggregatesMultipleFieldAndNestedViolations() {
        FluentValidator<OrderForm> validator = FluentValidator.<OrderForm>builder(ValidationMode.COLLECT_ALL)
                .notBlank("customerName", OrderForm::customerName, "Customer name required")
                .matches("email", OrderForm::email, EMAIL_PATTERN, "INVALID_EMAIL", "Email format invalid")
                .nested("shipping", OrderForm::shipping, addressValidator())
                .nestedEach("items", OrderForm::items, itemValidator())
                .build();

        OrderForm invalid = new OrderForm(
                "  ", "not-an-email", false, null,
                new Address("", "123"),
                List.of(new LineItem("OK-1", 1), new LineItem("", 0))
        );

        ValidationResult result = validator.validate(invalid);
        assertFalse(result.isValid());
        assertEquals(6, result.errorCount());
        assertEquals(1, result.violationsForField("customerName").size());
        assertEquals(1, result.violationsForField("shipping.zipCode").size());
        assertEquals(1, result.violationsForField("items[1].sku").size());
        assertEquals(1, result.violationsForField("items[1].quantity").size());
        assertTrue(result.errorCodes().containsAll(List.of("NOT_BLANK", "INVALID_EMAIL", "INVALID_ZIP", "OUT_OF_RANGE")));
    }

    @Test
    void failFastModeStopsImmediatelyAfterFirstViolation() {
        FluentValidator<OrderForm> validator = FluentValidator.<OrderForm>builder(ValidationMode.FAIL_FAST)
                .notBlank("customerName", OrderForm::customerName, "Customer name required")
                .matches("email", OrderForm::email, EMAIL_PATTERN, "INVALID_EMAIL", "Email format invalid")
                .nested("shipping", OrderForm::shipping, addressValidator())
                .build();

        OrderForm invalid = new OrderForm("", "bad-email", false, null, new Address("", "abc"), List.of());

        ValidationResult result = validator.validate(invalid);
        assertEquals(1, result.errorCount());
        assertEquals("customerName", result.violations().get(0).fieldPath());
        assertEquals("NOT_BLANK", result.violations().get(0).errorCode());
    }

    @Test
    void whenBlockExecutesOnlyWhenConditionIsTrue() {
        FluentValidator<OrderForm> validator = FluentValidator.<OrderForm>builder()
                .when(OrderForm::corporate, b -> b
                        .notBlank("taxId", OrderForm::taxId, "Tax ID required")
                        .minLength("taxId", OrderForm::taxId, 10, "Tax ID must be at least 10 chars"))
                .build();

        OrderForm personalOrder = new OrderForm("Bob", "bob@example.com", false, null, null, List.of());
        assertTrue(validator.validate(personalOrder).isValid());

        OrderForm corporateOrder = new OrderForm("Corp", "corp@example.com", true, "123", null, List.of());
        ValidationResult corpResult = validator.validate(corporateOrder);
        assertEquals(1, corpResult.errorCount());
        assertEquals("MIN_LENGTH", corpResult.violations().get(0).errorCode());
    }

    @Test
    void validateOrThrowThrowsDomainValidationExceptionWithResult() {
        FluentValidator<Address> validator = addressValidator();
        Address bad = new Address("", "999");

        DomainValidationException ex = assertThrows(DomainValidationException.class, () -> validator.validateOrThrow(bad));
        assertEquals(2, ex.result().errorCount());
        assertTrue(ex.getMessage().contains("zipCode"));
    }

    @Test
    void nullTargetProducesRootNullViolation() {
        FluentValidator<Address> validator = addressValidator();
        ValidationResult result = validator.validate(null);

        assertFalse(result.isValid());
        assertEquals(1, result.errorCount());
        assertEquals("$root", result.violations().get(0).fieldPath());
        assertEquals("NULL_TARGET", result.violations().get(0).errorCode());
    }
}
