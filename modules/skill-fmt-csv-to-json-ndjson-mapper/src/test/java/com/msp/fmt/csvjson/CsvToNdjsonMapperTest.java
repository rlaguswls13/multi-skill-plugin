package com.msp.fmt.csvjson;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CsvToNdjsonMapperTest {

    @Test
    void convertsCsvToTypedNdjson() {
        String csv = "id,name,active\n1,\"Kim, Min\",true\n2,Lee,false\n";
        String ndjson = CsvToNdjsonMapper.toNdjson(csv, true);
        assertEquals("{\"id\":1,\"name\":\"Kim, Min\",\"active\":true}\n{\"id\":2,\"name\":\"Lee\",\"active\":false}", ndjson);
    }

    @Test
    void supportsStringOnlyJsonArray() {
        String arr = CsvToNdjsonMapper.toJsonArray("code,val\n001,42", false);
        assertEquals("[{\"code\":\"001\",\"val\":\"42\"}]", arr);
    }

    @Test
    void handlesHeaderOnlyCsv() {
        assertEquals("", CsvToNdjsonMapper.toNdjson("a,b\n", true));
    }
}
