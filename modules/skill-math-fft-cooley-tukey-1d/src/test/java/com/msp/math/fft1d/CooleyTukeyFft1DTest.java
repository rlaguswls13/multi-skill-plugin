package com.msp.math.fft1d;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CooleyTukeyFft1DTest {

    @Test
    void detectsSingleSineWaveFrequencyPeak() {
        int n = 64;
        double[] signal = new double[n];
        for (int i = 0; i < n; i++) {
            signal[i] = Math.sin(2.0 * Math.PI * 4.0 * i / n);
        }
        double[] mags = CooleyTukeyFft1D.magnitudes(CooleyTukeyFft1D.fft(signal));
        assertEquals(32.0, mags[4], 1e-6);
        assertEquals(0.0, mags[1], 1e-6);
    }

    @Test
    void inverseFftRecoversOriginalSignal() {
        double[] signal = {1.0, 2.0, -1.0, 0.5, 3.0, -2.0, 0.0, 1.5};
        var recovered = CooleyTukeyFft1D.ifft(CooleyTukeyFft1D.fft(signal));
        for (int i = 0; i < signal.length; i++) {
            assertEquals(signal[i], recovered[i].re(), 1e-9);
            assertEquals(0.0, recovered[i].im(), 1e-9);
        }
    }

    @Test
    void rejectsNonPowerOfTwoLength() {
        assertThrows(IllegalArgumentException.class, () -> CooleyTukeyFft1D.fft(new double[]{1, 2, 3}));
    }
}
