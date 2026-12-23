package com.msp.ds.piecetable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Piece Table text buffer backed by an immutable original buffer and append-only add buffer with Undo/Redo.
 */
public final class PieceTableUndoBuffer {

    private enum Source { ORIGINAL, ADD }

    private record Piece(Source source, int start, int length) {
    }

    private final String original;
    private final StringBuilder addBuffer = new StringBuilder();
    private List<Piece> pieces = new ArrayList<>();
    private final Deque<List<Piece>> undoStack = new ArrayDeque<>();
    private final Deque<List<Piece>> redoStack = new ArrayDeque<>();

    public PieceTableUndoBuffer(String initialText) {
        this.original = Objects.requireNonNull(initialText, "initialText must not be null");
        if (!initialText.isEmpty()) {
            pieces.add(new Piece(Source.ORIGINAL, 0, initialText.length()));
        }
    }

    public int length() {
        int sum = 0;
        for (Piece p : pieces) sum += p.length();
        return sum;
    }

    public void insert(int offset, String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (offset < 0 || offset > length()) throw new IndexOutOfBoundsException("Offset: " + offset);
        if (text.isEmpty()) return;

        snapshotForUndo();
        int addStart = addBuffer.length();
        addBuffer.append(text);
        Piece inserted = new Piece(Source.ADD, addStart, text.length());

        List<Piece> next = new ArrayList<>(pieces.size() + 2);
        int pos = 0;
        boolean placed = false;
        for (Piece p : pieces) {
            if (!placed && offset >= pos && offset <= pos + p.length()) {
                int rel = offset - pos;
                if (rel > 0) next.add(new Piece(p.source(), p.start(), rel));
                next.add(inserted);
                if (rel < p.length()) next.add(new Piece(p.source(), p.start() + rel, p.length() - rel));
                placed = true;
            } else {
                next.add(p);
            }
            pos += p.length();
        }
        if (!placed) next.add(inserted);
        pieces = next;
    }

    public void delete(int offset, int deleteLen) {
        if (offset < 0 || deleteLen < 0 || offset + deleteLen > length()) {
            throw new IndexOutOfBoundsException();
        }
        if (deleteLen == 0) return;
        snapshotForUndo();
        int delEnd = offset + deleteLen;
        List<Piece> next = new ArrayList<>(pieces.size());
        int pos = 0;
        for (Piece p : pieces) {
            int pEnd = pos + p.length();
            if (pEnd <= offset || pos >= delEnd) {
                next.add(p);
            } else {
                if (pos < offset) {
                    next.add(new Piece(p.source(), p.start(), offset - pos));
                }
                if (pEnd > delEnd) {
                    int skip = delEnd - pos;
                    next.add(new Piece(p.source(), p.start() + skip, pEnd - delEnd));
                }
            }
            pos = pEnd;
        }
        pieces = next;
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        redoStack.push(List.copyOf(pieces));
        pieces = new ArrayList<>(undoStack.pop());
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        undoStack.push(List.copyOf(pieces));
        pieces = new ArrayList<>(redoStack.pop());
        return true;
    }

    public String text() {
        StringBuilder sb = new StringBuilder(length());
        for (Piece p : pieces) {
            if (p.source() == Source.ORIGINAL) {
                sb.append(original, p.start(), p.start() + p.length());
            } else {
                sb.append(addBuffer, p.start(), p.start() + p.length());
            }
        }
        return sb.toString();
    }

    private void snapshotForUndo() {
        undoStack.push(List.copyOf(pieces));
        redoStack.clear();
    }
}
