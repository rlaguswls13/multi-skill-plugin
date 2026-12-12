package com.msp.sys.casblob;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentAddressedBlobStoreTest {

    @Test
    void putStoresInShardedLayoutAndGetReturnsExactBytes(@TempDir Path tempDir) throws IOException {
        ContentAddressedBlobStore store = ContentAddressedBlobStore.open(tempDir.resolve("blobs"));
        byte[] payload = "immutable-artifact-v1".getBytes(StandardCharsets.UTF_8);

        String hash = store.put(payload);
        assertEquals(64, hash.length());

        Path expectedPath = store.rootDirectory()
                .resolve(hash.substring(0, 2))
                .resolve(hash.substring(2, 4))
                .resolve(hash);
        assertEquals(expectedPath, store.blobPath(hash));
        assertTrue(Files.isRegularFile(expectedPath));
        assertArrayEquals(payload, store.get(hash).orElseThrow());
    }

    @Test
    void deduplicationStoresIdenticalContentOnlyOnce(@TempDir Path tempDir) throws IOException {
        ContentAddressedBlobStore store = ContentAddressedBlobStore.open(tempDir);
        byte[] data = "deduplicated-payload".getBytes(StandardCharsets.UTF_8);

        String h1 = store.put(data);
        String h2 = store.put(data);

        assertEquals(h1, h2);
        BlobStoreStats stats = store.stats();
        assertEquals(1L, stats.blobCount());
        assertEquals(data.length, stats.totalBytes());
    }

    @Test
    void verifyDetectsIntegrityAndBitRotCorruption(@TempDir Path tempDir) throws IOException {
        ContentAddressedBlobStore store = ContentAddressedBlobStore.open(tempDir);
        String hash = store.putUtf8("original-content");

        assertTrue(store.verify(hash));
        assertFalse(store.verify("0".repeat(64)));

        // Simulate bit-rot on disk
        Path blobFile = store.blobPath(hash);
        Files.writeString(blobFile, "corrupted-content", StandardCharsets.UTF_8);

        assertFalse(store.verify(hash));
    }

    @Test
    void deleteRemovesBlobAndReturnsFalseWhenMissing(@TempDir Path tempDir) throws IOException {
        ContentAddressedBlobStore store = ContentAddressedBlobStore.open(tempDir);
        String hash = store.putUtf8("ephemeral-blob");

        assertTrue(store.exists(hash));
        assertTrue(store.delete(hash));
        assertFalse(store.exists(hash));
        assertEquals(Optional.empty(), store.get(hash));
        assertFalse(store.delete(hash));
    }

    @Test
    void listHashesAndStatsReflectMultipleBlobs(@TempDir Path tempDir) throws IOException {
        ContentAddressedBlobStore store = ContentAddressedBlobStore.open(tempDir);
        String h1 = store.putUtf8("blob-one");
        String h2 = store.putUtf8("blob-two-longer");
        String h3 = store.put(new byte[0]);

        List<String> hashes = store.listHashes();
        assertEquals(3, hashes.size());
        assertTrue(hashes.containsAll(List.of(h1, h2, h3)));

        BlobStoreStats stats = store.stats();
        assertEquals(3L, stats.blobCount());
        assertEquals("blob-one".length() + "blob-two-longer".length(), stats.totalBytes());
    }

    @Test
    void invalidHashFormatsRejectedToPreventPathTraversal(@TempDir Path tempDir) throws IOException {
        ContentAddressedBlobStore store = ContentAddressedBlobStore.open(tempDir);

        assertThrows(IllegalArgumentException.class, () -> store.get(null));
        assertThrows(IllegalArgumentException.class, () -> store.get("too-short"));
        assertThrows(IllegalArgumentException.class, () -> store.get("../" + "a".repeat(61)));
        assertThrows(IllegalArgumentException.class, () -> store.verify("g".repeat(64)));
        assertThrows(IllegalArgumentException.class, () -> store.delete(""));
    }
}
