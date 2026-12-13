package com.msp.bin.bech32;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class Bech32CodecTest {

    @Test
    void bip173AndBip350ValidVectorsDecodeAndReEncode() {
        // BIP-173 Bech32 empty payload vectors
        Bech32Codec.Decoded d1 = Bech32Codec.decode("A12UEL5L");
        assertEquals("a", d1.hrp());
        assertEquals(0, d1.data5Bit().length);
        assertEquals(Bech32Codec.Encoding.BECH32, d1.encoding());
        assertEquals("a12uel5l", Bech32Codec.encode("a", d1.data5Bit(), Bech32Codec.Encoding.BECH32));

        // BIP-350 Bech32m empty payload vectors
        Bech32Codec.Decoded d2 = Bech32Codec.decode("A1LQFN3A");
        assertEquals("a", d2.hrp());
        assertEquals(0, d2.data5Bit().length);
        assertEquals(Bech32Codec.Encoding.BECH32M, d2.encoding());
        assertEquals("a1lqfn3a", Bech32Codec.encode("a", d2.data5Bit(), Bech32Codec.Encoding.BECH32M));

        // Long 90-char BIP-173 vector
        String longVec = "an83characterlonghumanreadablepartthatcontainsthenumber1andtheexcludedcharactersbio1tt5tgs";
        Bech32Codec.Decoded d3 = Bech32Codec.decode(longVec);
        assertEquals(Bech32Codec.Encoding.BECH32, d3.encoding());
        assertEquals(longVec, Bech32Codec.encode(d3.hrp(), d3.data5Bit(), d3.encoding()));
    }

    @Test
    void segWitV0Bech32AndV1TaprootBech32mOfficialVectors() {
        // BIP-173 SegWit v0 P2WPKH
        String v0Addr = "BC1QW508D6QEJXTDG4Y5R3ZARVARY0C5XW7KV8F3T4";
        byte[] expectedV0Prog = HexFormat.of().parseHex("751e76e8199196d454941c45d1b3a323f1433bd6");
        Bech32Codec.SegWitAddress v0 = Bech32Codec.decodeSegWit(v0Addr);
        assertEquals("bc", v0.hrp());
        assertEquals(0, v0.witnessVersion());
        assertEquals(Bech32Codec.Encoding.BECH32, v0.encoding());
        assertArrayEquals(expectedV0Prog, v0.witnessProgram());
        assertEquals(v0Addr.toLowerCase(), Bech32Codec.encodeSegWit("bc", 0, expectedV0Prog));

        // BIP-350 SegWit v1 Taproot
        String v1Addr = "bc1p0xlxvlhemja6c4dqv22uapctqupfhlxm9h8z3k2e72q4k9hcz7vqzk5jj0";
        byte[] expectedV1Prog = HexFormat.of().parseHex(
                "79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798");
        Bech32Codec.SegWitAddress v1 = Bech32Codec.decodeSegWit(v1Addr);
        assertEquals("bc", v1.hrp());
        assertEquals(1, v1.witnessVersion());
        assertEquals(Bech32Codec.Encoding.BECH32M, v1.encoding());
        assertArrayEquals(expectedV1Prog, v1.witnessProgram());
        assertEquals(v1Addr, Bech32Codec.encodeSegWit("bc", 1, expectedV1Prog));
    }

    @Test
    void arbitrary8BitPayloadRoundTripViaConvertBits() {
        byte[] payload = "msp-token-2026".getBytes(StandardCharsets.UTF_8);
        String encodedB32 = Bech32Codec.encodeBytes("msp", payload, Bech32Codec.Encoding.BECH32);
        String encodedB32m = Bech32Codec.encodeBytes("msp", payload, Bech32Codec.Encoding.BECH32M);
        assertNotEquals(encodedB32, encodedB32m);
        assertArrayEquals(payload, Bech32Codec.decodeBytes(encodedB32));
        assertArrayEquals(payload, Bech32Codec.decodeBytes(encodedB32m));
    }

    @Test
    void singleCharacterCorruptionIsDetectedByPolymodChecksum() {
        String valid = Bech32Codec.encodeBytes("key", new byte[]{1, 2, 3, 4, 5, 6, 7, 8}, Bech32Codec.Encoding.BECH32M);
        char last = valid.charAt(valid.length() - 1);
        char mutated = (last == 'q') ? 'p' : 'q';
        String corrupted = valid.substring(0, valid.length() - 1) + mutated;
        assertThrows(IllegalArgumentException.class, () -> Bech32Codec.decode(corrupted));
    }

    @Test
    void mixedCaseInvalidHrpAndWrongSegWitEncodingRejected() {
        // Mixed case rejected
        assertThrows(IllegalArgumentException.class, () -> Bech32Codec.decode("A12uel5l"));
        // Missing HRP / short checksum / invalid char ('b', 'i', 'o')
        assertThrows(IllegalArgumentException.class, () -> Bech32Codec.decode("12uel5l"));
        assertThrows(IllegalArgumentException.class, () -> Bech32Codec.decode("a12uel5"));
        assertThrows(IllegalArgumentException.class, () -> Bech32Codec.decode("a1b2uel5l"));
        // SegWit v0 encoded with Bech32m must fail decodeSegWit
        byte[] prog20 = new byte[20];
        byte[] prog5 = Bech32Codec.convertBits(prog20, 8, 5, true);
        byte[] v0WithBech32mData = new byte[1 + prog5.length];
        System.arraycopy(prog5, 0, v0WithBech32mData, 1, prog5.length);
        String wrongV0 = Bech32Codec.encode("bc", v0WithBech32mData, Bech32Codec.Encoding.BECH32M);
        assertThrows(IllegalArgumentException.class, () -> Bech32Codec.decodeSegWit(wrongV0));
        // Invalid SegWit v0 length (21 bytes)
        assertThrows(IllegalArgumentException.class, () -> Bech32Codec.encodeSegWit("bc", 0, new byte[21]));
    }
}
