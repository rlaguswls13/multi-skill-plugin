package com.msp.bin.execmagic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExecutableMagicInspectorTest {

    @Test
    void detectsElf64X86_64Header() {
        byte[] elf = new byte[20];
        elf[0] = 0x7F; elf[1] = 'E'; elf[2] = 'L'; elf[3] = 'F';
        elf[4] = 2; elf[5] = 1; elf[18] = 0x3E; elf[19] = 0x00;
        var h = ExecutableMagicInspector.inspect(elf);
        assertEquals(ExecutableMagicInspector.Format.ELF, h.format());
        assertEquals(64, h.bits());
        assertEquals("x86_64", h.archHint());
    }

    @Test
    void detectsWasmAndPeMagic() {
        assertEquals(ExecutableMagicInspector.Format.WASM,
                ExecutableMagicInspector.inspect(new byte[]{0x00, 'a', 's', 'm', 1, 0, 0, 0}).format());
        assertEquals(ExecutableMagicInspector.Format.PE_MZ,
                ExecutableMagicInspector.inspect(new byte[]{'M', 'Z', (byte) 0x90, 0x00}).format());
    }

    @Test
    void returnsUnknownForShortOrRandomData() {
        assertEquals(ExecutableMagicInspector.Format.UNKNOWN,
                ExecutableMagicInspector.inspect(new byte[]{1, 2}).format());
    }
}
