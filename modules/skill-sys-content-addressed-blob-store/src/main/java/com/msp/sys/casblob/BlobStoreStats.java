package com.msp.sys.casblob;

/**
 * Aggregate metrics for a {@link ContentAddressedBlobStore}.
 */
public record BlobStoreStats(long blobCount, long totalBytes) {
}
