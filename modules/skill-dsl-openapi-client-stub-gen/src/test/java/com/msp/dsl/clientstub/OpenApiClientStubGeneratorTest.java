package com.msp.dsl.clientstub;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiClientStubGeneratorTest {

    @Test
    void generatesTypedClientMethodsWithPathParamsAndBody() {
        String code = OpenApiClientStubGenerator.generateClientInterface("com.acme.client", "OrdersClient", List.of(
                new OpenApiClientStubGenerator.EndpointSpec("getOrder", "GET", "/orders/{orderId}", null, "OrderDto"),
                new OpenApiClientStubGenerator.EndpointSpec("createOrder", "POST", "/orders", "CreateOrderReq", "OrderDto")
        ));
        assertTrue(code.contains("public interface OrdersClient"));
        assertTrue(code.contains("OrderDto getOrder(String orderId);"));
        assertTrue(code.contains("OrderDto createOrder(CreateOrderReq body);"));
    }

    @Test
    void defaultsToVoidWhenResponseTypeOmitted() {
        String code = OpenApiClientStubGenerator.generateClientInterface(null, "HealthClient", List.of(
                new OpenApiClientStubGenerator.EndpointSpec("ping", "HEAD", "/health", null, null)
        ));
        assertTrue(code.contains("void ping();"));
    }

    @Test
    void rejectsInvalidPathOrInterfaceName() {
        assertThrows(IllegalArgumentException.class,
                () -> new OpenApiClientStubGenerator.EndpointSpec("op", "GET", "no-slash", null, "String"));
        assertThrows(IllegalArgumentException.class,
                () -> OpenApiClientStubGenerator.generateClientInterface("p", "badName", List.of()));
    }
}
