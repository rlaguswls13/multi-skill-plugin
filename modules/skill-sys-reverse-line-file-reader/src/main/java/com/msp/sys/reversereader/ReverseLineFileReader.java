package com.msp.sys.reversereader;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Memory-efficient reverse line streaming reader that reads a file backwards from EOF to BOF
 * in configurable byte chunks via {@link SeekableByteChannel}.
 *
 * <p>Supports multi-byte UTF-8 characters split across chunk boundaries, both {@code \n} and
 * {@code \r\n} line endings, {@link #tail(Path, int)} convenience helpers, and {@link AutoCloseable}
 * resource management.
 */
public final class ReverseLineFileReader implements AutoCloseable, Iterable<String> {

    public static final int DEFAULT_CHUNK_SIZE = 8192;

    private final SeekableByteChannel channel;
    private final Charset charset;
    private final byte[] buffer;
    private final ByteArrayOutputStream reversedLineBytes = new ByteArrayOutputStream(256);

    private long nextChunkEnd;
    private int bufferIndex = -1;
    private boolean finished;
    private boolean closed;

    private ReverseLineFileReader(Path file, int chunkSizeBytes, Charset charset) throws IOException {
        Objects.requireNonNull(file, "file must not be null");
        Objects.requireNonNull(charset, "charset must not be null");
        if (chunkSizeBytes < 1) {
            throw new IllegalArgumentException("chunkSizeBytes must be >= 1: " + chunkSizeBytes);
        }
        this.charset = charset;
        this.buffer = new byte[chunkSizeBytes];
        this.channel = Files.newByteChannel(file, StandardOpenOption.READ);
        try {
            this.nextChunkEnd = channel.size();
            if (this.nextChunkEnd == 0L) {
                this.finished = true;
            } else {
                // Skip a single trailing line terminator at EOF so "a\nb\n" yields ["b", "a"]
                if (peekPrevByte() == '\n') {
                    readPrevByte();
                    if (peekPrevByte() == '\r') {
                        readPrevByte();
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            this.closed = true;
            this.channel.close();
            throw e;
        }
    }

    public static ReverseLineFileReader open(Path file) throws IOException {
        return new ReverseLineFileReader(file, DEFAULT_CHUNK_SIZE, StandardCharsets.UTF_8);
    }

    public static ReverseLineFileReader open(Path file, int chunkSizeBytes) throws IOException {
        return new ReverseLineFileReader(file, chunkSizeBytes, StandardCharsets.UTF_8);
    }

    public static ReverseLineFileReader open(Path file, int chunkSizeBytes, Charset charset) throws IOException {
        return new ReverseLineFileReader(file, chunkSizeBytes, charset);
    }

    /**
     * Reads the last {@code maxLines} lines of {@code file} in normal chronological order
     * (matching Unix {@code tail -n}).
     */
    public static List<String> tail(Path file, int maxLines) throws IOException {
        return tail(file, maxLines, DEFAULT_CHUNK_SIZE, StandardCharsets.UTF_8);
    }

    /**
     * Reads the last {@code maxLines} lines of {@code file} in normal chronological order
     * using the specified chunk size and charset.
     */
    public static List<String> tail(Path file, int maxLines, int chunkSizeBytes, Charset charset) throws IOException {
        if (maxLines < 0) {
            throw new IllegalArgumentException("maxLines must be >= 0: " + maxLines);
        }
        if (maxLines == 0) {
            Objects.requireNonNull(file, "file must not be null");
            return List.of();
        }
        try (ReverseLineFileReader reader = open(file, chunkSizeBytes, charset)) {
            List<String> lines = reader.readLastLines(maxLines);
            Collections.reverse(lines);
            return lines;
        }
    }

    /**
     * Reads the next line moving backwards toward the beginning of the file,
     * or returns {@code null} when BOF has been reached.
     */
    public String readLine() throws IOException {
        ensureOpen();
        if (finished) {
            return null;
        }
        reversedLineBytes.reset();
        while (true) {
            int b = readPrevByte();
            if (b == -1) {
                finished = true;
                break;
            }
            if (b == '\n') {
                if (peekPrevByte() == '\r') {
                    readPrevByte();
                }
                break;
            }
            reversedLineBytes.write(b);
        }
        byte[] bytes = reversedLineBytes.toByteArray();
        reverseInPlace(bytes);
        return new String(bytes, charset);
    }

    /**
     * Reads up to {@code maxLines} lines in reverse order (newest/last line first).
     */
    public List<String> readLastLines(int maxLines) throws IOException {
        ensureOpen();
        if (maxLines < 0) {
            throw new IllegalArgumentException("maxLines must be >= 0: " + maxLines);
        }
        List<String> result = new ArrayList<>(Math.min(maxLines, 256));
        for (int i = 0; i < maxLines; i++) {
            String line = readLine();
            if (line == null) {
                break;
            }
            result.add(line);
        }
        return result;
    }

    /**
     * Returns a lazy {@link Stream} of lines from EOF backwards.
     * The caller remains responsible for closing this reader (or closing the returned stream).
     */
    public Stream<String> stream() {
        Spliterator<String> spliterator = Spliterators.spliteratorUnknownSize(
                iterator(),
                Spliterator.ORDERED | Spliterator.NONNULL
        );
        return StreamSupport.stream(spliterator, false).onClose(() -> {
            try {
                close();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    @Override
    public Iterator<String> iterator() {
        return new Iterator<>() {
            private String nextLine;
            private boolean fetched;

            @Override
            public boolean hasNext() {
                if (!fetched) {
                    try {
                        nextLine = readLine();
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    fetched = true;
                }
                return nextLine != null;
            }

            @Override
            public String next() {
                if (!hasNext()) {
                    throw new NoSuchElementException("No more lines");
                }
                fetched = false;
                return nextLine;
            }
        };
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() throws IOException {
        if (!closed) {
            closed = true;
            channel.close();
        }
    }

    private int readPrevByte() throws IOException {
        if (bufferIndex < 0 && !loadPreviousChunk()) {
            return -1;
        }
        return buffer[bufferIndex--] & 0xFF;
    }

    private int peekPrevByte() throws IOException {
        if (bufferIndex < 0 && !loadPreviousChunk()) {
            return -1;
        }
        return buffer[bufferIndex] & 0xFF;
    }

    private boolean loadPreviousChunk() throws IOException {
        if (nextChunkEnd <= 0L) {
            return false;
        }
        long chunkStart = Math.max(0L, nextChunkEnd - buffer.length);
        int toRead = (int) (nextChunkEnd - chunkStart);
        channel.position(chunkStart);
        ByteBuffer wrap = ByteBuffer.wrap(buffer, 0, toRead);
        while (wrap.hasRemaining()) {
            int r = channel.read(wrap);
            if (r < 0) {
                break;
            }
        }
        int bytesRead = wrap.position();
        nextChunkEnd = chunkStart;
        bufferIndex = bytesRead - 1;
        return bytesRead > 0;
    }

    private static void reverseInPlace(byte[] bytes) {
        int left = 0;
        int right = bytes.length - 1;
        while (left < right) {
            byte tmp = bytes[left];
            bytes[left] = bytes[right];
            bytes[right] = tmp;
            left++;
            right--;
        }
    }

    private void ensureOpen() throws IOException {
        if (closed) {
            throw new IOException("ReverseLineFileReader is closed");
        }
    }
}
