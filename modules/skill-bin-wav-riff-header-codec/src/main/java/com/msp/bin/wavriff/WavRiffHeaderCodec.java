package com.msp.bin.wavriff;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * RIFF/WAV PCM 44-byte header encoder and parser with duration calculation.
 */
public final class WavRiffHeaderCodec {

    public record WavHeader(int audioFormat, int channels, int sampleRate, int bitsPerSample, long dataSizeBytes) {
        public double durationSeconds() {
            long byteRate = (long) sampleRate * channels * (bitsPerSample / 8);
            return byteRate == 0 ? 0.0 : (double) dataSizeBytes / byteRate;
        }
    }

    private WavRiffHeaderCodec() {
    }

    public static byte[] encodePcmHeader(int channels, int sampleRate, int bitsPerSample, int dataSizeBytes) {
        if (channels <= 0 || sampleRate <= 0 || bitsPerSample <= 0 || dataSizeBytes < 0) {
            throw new IllegalArgumentException("Invalid WAV parameters");
        }
        int blockAlign = channels * (bitsPerSample / 8);
        int byteRate = sampleRate * blockAlign;
        ByteBuffer buf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        buf.put("RIFF".getBytes(StandardCharsets.US_ASCII));
        buf.putInt(36 + dataSizeBytes);
        buf.put("WAVE".getBytes(StandardCharsets.US_ASCII));
        buf.put("fmt ".getBytes(StandardCharsets.US_ASCII));
        buf.putInt(16); // PCM subchunk size
        buf.putShort((short) 1); // PCM format
        buf.putShort((short) channels);
        buf.putInt(sampleRate);
        buf.putInt(byteRate);
        buf.putShort((short) blockAlign);
        buf.putShort((short) bitsPerSample);
        buf.put("data".getBytes(StandardCharsets.US_ASCII));
        buf.putInt(dataSizeBytes);
        return buf.array();
    }

    public static WavHeader parse(byte[] wavBytes) {
        Objects.requireNonNull(wavBytes, "wavBytes must not be null");
        if (wavBytes.length < 44) {
            throw new IllegalArgumentException("WAV header requires at least 44 bytes");
        }
        String riff = new String(wavBytes, 0, 4, StandardCharsets.US_ASCII);
        String wave = new String(wavBytes, 8, 4, StandardCharsets.US_ASCII);
        if (!"RIFF".equals(riff) || !"WAVE".equals(wave)) {
            throw new IllegalArgumentException("Not a RIFF/WAVE stream");
        }
        ByteBuffer buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN);
        int audioFormat = buf.getShort(20) & 0xFFFF;
        int channels = buf.getShort(22) & 0xFFFF;
        int sampleRate = buf.getInt(24);
        int bitsPerSample = buf.getShort(34) & 0xFFFF;
        long dataSize = Integer.toUnsignedLong(buf.getInt(40));
        return new WavHeader(audioFormat, channels, sampleRate, bitsPerSample, dataSize);
    }
}
