package com.msp.text.tst;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TernarySearchTreeDictTest {

    @Test
    void insertsLooksUpAndAutocompletesPrefixes() {
        var tst = new TernarySearchTreeDict<Integer>();
        tst.put("shell", 1);
        tst.put("shore", 2);
        tst.put("sea", 3);
        tst.put("she", 4);

        assertEquals(4, tst.size());
        assertEquals(Optional.of(1), tst.get("shell"));
        assertEquals(Optional.empty(), tst.get("sh"));
        assertEquals(List.of("she", "shell", "shore"), tst.keysWithPrefix("sh"));
    }

    @Test
    void updatesExistingKeyWithoutChangingSize() {
        var tst = new TernarySearchTreeDict<String>();
        tst.put("abc", "v1");
        tst.put("abc", "v2");
        assertEquals(1, tst.size());
        assertEquals(Optional.of("v2"), tst.get("abc"));
    }

    @Test
    void rejectsEmptyKey() {
        var tst = new TernarySearchTreeDict<String>();
        assertThrows(IllegalArgumentException.class, () -> tst.put("", "x"));
    }
}
