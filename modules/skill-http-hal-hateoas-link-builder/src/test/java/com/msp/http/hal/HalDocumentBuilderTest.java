package com.msp.http.hal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HalDocumentBuilderTest {

    @Test
    void buildsHalResourceWithSelfAndNextLinks() {
        String json = HalDocumentBuilder.create()
                .property("id", 101)
                .property("name", "Widget")
                .self("/api/orders/101")
                .link("next", "/api/orders/102")
                .toJson();

        assertTrue(json.contains("\"id\":101"));
        assertTrue(json.contains("\"_links\":{\"self\":{\"href\":\"/api/orders/101\"},\"next\":{\"href\":\"/api/orders/102\"}}"));
    }

    @Test
    void supportsTemplatedLinksWithTitleAndType() {
        String json = HalDocumentBuilder.create()
                .link("search", new HalDocumentBuilder.HalLink("/api/items{?q}", true, "Search Items", "application/hal+json"))
                .toJson();

        assertTrue(json.contains("\"templated\":true"));
        assertTrue(json.contains("\"title\":\"Search Items\""));
        assertTrue(json.contains("\"type\":\"application/hal+json\""));
    }

    @Test
    void rendersMultipleLinksWithSameRelAsArray() {
        String json = HalDocumentBuilder.create()
                .link("item", "/api/items/1")
                .link("item", "/api/items/2")
                .toJson();

        assertTrue(json.contains("\"item\":[{\"href\":\"/api/items/1\"},{\"href\":\"/api/items/2\"}]"));
    }

    @Test
    void embedsChildHalResources() {
        HalDocumentBuilder child = HalDocumentBuilder.create().property("sku", "A1").self("/api/skus/A1");
        String json = HalDocumentBuilder.create()
                .property("count", 1)
                .self("/api/skus")
                .embed("items", child)
                .toJson();

        assertTrue(json.contains("\"_embedded\":{\"items\":[{\"sku\":\"A1\",\"_links\":{\"self\":{\"href\":\"/api/skus/A1\"}}}]}"));
    }

    @Test
    void handlesNullAndBooleanProperties() {
        String json = HalDocumentBuilder.create()
                .property("active", true)
                .property("note", null)
                .toJson();

        assertEquals("{\"active\":true,\"note\":null}", json);
    }
}
