package com.msp.ds.gapbuf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GapBufferTextEditorTest {

    @Test
    void insertsMovesCursorAndDeletesAccurately() {
        var editor = new GapBufferTextEditor("Hello World");
        editor.moveCursor(5);
        editor.insert(" Fast");
        assertEquals("Hello Fast World", editor.toString());

        editor.deleteBefore(5);
        assertEquals("Hello World", editor.toString());
    }

    @Test
    void growsInternalGapAutomatically() {
        var editor = new GapBufferTextEditor(4);
        String chunk = "0123456789abcdef";
        editor.insert(chunk);
        editor.insert(chunk);
        assertEquals(32, editor.length());
        assertEquals(chunk + chunk, editor.toString());
    }

    @Test
    void rejectsOutOfBoundsCursor() {
        var editor = new GapBufferTextEditor("abc");
        assertThrows(IndexOutOfBoundsException.class, () -> editor.moveCursor(10));
    }
}
