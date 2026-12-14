package com.msp.fmt.xmltojson;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class XmlToJsonConverterTest {

    @Test
    void convertsNestedXmlWithAttributesAndText() {
        String xml = "<order id=\"10\"><customer>Kim</customer><total currency=\"KRW\">50000</total></order>";
        String json = XmlToJsonConverter.toJson(xml);
        assertTrue(json.contains("\"@id\":\"10\""));
        assertTrue(json.contains("\"customer\":\"Kim\""));
        assertTrue(json.contains("\"@currency\":\"KRW\""));
        assertTrue(json.contains("\"#text\":\"50000\""));
    }

    @Test
    void promotesRepeatedSiblingElementsToJsonArray() {
        String xml = "<tags><tag>java</tag><tag>xml</tag><tag>json</tag></tags>";
        @SuppressWarnings("unchecked")
        Map<String, Object> tags = (Map<String, Object>) XmlToJsonConverter.toMap(xml).get("tags");
        assertEquals(List.of("java", "xml", "json"), tags.get("tag"));
    }

    @Test
    void handlesEmptyLeafElement() {
        assertEquals("{\"ping\":\"\"}", XmlToJsonConverter.toJson("<ping/>"));
    }

    @Test
    void escapesJsonSpecialCharactersInXmlText() {
        String json = XmlToJsonConverter.toJson("<msg>say \"hi\"</msg>");
        assertEquals("{\"msg\":\"say \\\"hi\\\"\"}", json);
    }

    @Test
    void rejectsXxeDoctype() {
        String xxe = "<!DOCTYPE a [<!ENTITY x \"1\">]><a>&x;</a>";
        assertThrows(IllegalArgumentException.class, () -> XmlToJsonConverter.toJson(xxe));
    }
}
