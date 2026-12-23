package com.msp.ds.gapbuf;

import java.util.Objects;

/**
 * Gap Buffer text editor data structure optimized for O(1) cursor-localized insertions and deletions.
 */
public final class GapBufferTextEditor {

    private char[] buf;
    private int gapStart;
    private int gapEnd;

    public GapBufferTextEditor(int initialCapacity) {
        int cap = Math.max(16, initialCapacity);
        this.buf = new char[cap];
        this.gapStart = 0;
        this.gapEnd = cap;
    }

    public GapBufferTextEditor(String initialText) {
        Objects.requireNonNull(initialText, "initialText must not be null");
        int cap = Math.max(16, initialText.length() * 2);
        this.buf = new char[cap];
        initialText.getChars(0, initialText.length(), buf, 0);
        this.gapStart = initialText.length();
        this.gapEnd = cap;
    }

    public int length() {
        return buf.length - (gapEnd - gapStart);
    }

    public int cursor() {
        return gapStart;
    }

    public void moveCursor(int position) {
        if (position < 0 || position > length()) {
            throw new IndexOutOfBoundsException("Cursor position: " + position);
        }
        while (position < gapStart) {
            buf[--gapEnd] = buf[--gapStart];
        }
        while (position > gapStart) {
            buf[gapStart++] = buf[gapEnd++];
        }
    }

    public void insert(String text) {
        Objects.requireNonNull(text, "text must not be null");
        ensureGap(text.length());
        for (int i = 0; i < text.length(); i++) {
            buf[gapStart++] = text.charAt(i);
        }
    }

    public void deleteBefore(int count) {
        if (count < 0) throw new IllegalArgumentException("count must be >= 0");
        gapStart = Math.max(0, gapStart - count);
    }

    private void ensureGap(int needed) {
        int currentGap = gapEnd - gapStart;
        if (currentGap >= needed) return;
        int newCap = Math.max(buf.length * 2, length() + needed + 16);
        char[] next = new char[newCap];
        System.arraycopy(buf, 0, next, 0, gapStart);
        int afterLen = buf.length - gapEnd;
        int newGapEnd = newCap - afterLen;
        System.arraycopy(buf, gapEnd, next, newGapEnd, afterLen);
        buf = next;
        gapEnd = newGapEnd;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(length());
        sb.append(buf, 0, gapStart);
        sb.append(buf, gapEnd, buf.length - gapEnd);
        return sb.toString();
    }
}
