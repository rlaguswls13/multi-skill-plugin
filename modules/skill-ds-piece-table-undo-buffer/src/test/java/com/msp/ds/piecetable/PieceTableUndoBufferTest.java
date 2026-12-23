package com.msp.ds.piecetable;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PieceTableUndoBufferTest {

    @Test
    void supportsInsertDeleteUndoAndRedo() {
        var buf = new PieceTableUndoBuffer("Hello World");
        buf.insert(5, " Piece");
        assertEquals("Hello Piece World", buf.text());

        buf.delete(0, 6);
        assertEquals("Piece World", buf.text());

        assertTrue(buf.undo());
        assertEquals("Hello Piece World", buf.text());

        assertTrue(buf.undo());
        assertEquals("Hello World", buf.text());

        assertTrue(buf.redo());
        assertEquals("Hello Piece World", buf.text());
    }

    @Test
    void clearsRedoStackOnNewEdit() {
        var buf = new PieceTableUndoBuffer("abc");
        buf.insert(3, "d");
        buf.undo();
        buf.insert(3, "x");
        assertFalse(buf.redo());
        assertEquals("abcx", buf.text());
    }

    @Test
    void rejectsOutOfBoundsOffset() {
        var buf = new PieceTableUndoBuffer("hi");
        assertThrows(IndexOutOfBoundsException.class, () -> buf.insert(5, "x"));
    }
}
