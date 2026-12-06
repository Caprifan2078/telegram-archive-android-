package org.openarchive.telegram;

import java.io.InterruptedIOException;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

/** Experimental offline spectral attenuation. Does not modify source PCM or timestamps. */
final class SpeechNoiseReduction {
    private static final double MIN_GAIN = 0.35;
    private static final double SUBTRACTION = 1.15;

    static float[] apply(float[] input, int rate, AtomicBoolean cancel) throws InterruptedIOException {
        check(cancel);
        if (rate < 8000 || rate > 96000 || input.length < rate / 4) return input;
        int n = 256;
        while (n < rate * 0.025 && n < 2048) n <<= 1;
        int hop = n / 2;
        int frames = (input.length + hop - 1) / hop + 1;
        double[] window = new double[n];
        for (int i = 0; i < n; i++) window[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / n);
        double[] energy = new double[frames];
        for (int f = 0; f < frames; f++) {
            check(cancel);
            int start = (f - 1) * hop;
            for (int i = 0; i < n; i++) {
                int p = start + i;
                if (p >= 0 && p < input.length) {
                    double x = input[p] * window[i];
                    energy[f] += x * x;
                }
            }
        }
        double[] sorted = energy.clone();
        Arrays.sort(sorted);
        double quiet = sorted[frames / 5];
        // Without a meaningful energy floor, do not modify an already quiet recording.
        if (quiet < 1e-8) return input;
        double[] real = new double[n], imag = new double[n], noise = new double[n];
        int used = 0;
        for (int f = 1; f < frames - 1; f++) {
            check(cancel);
            if (energy[f] > quiet) continue;
            load(input, (f - 1) * hop, window, real, imag);
            fft(real, imag, false);
            for (int k = 0; k < n; k++) noise[k] += real[k] * real[k] + imag[k] * imag[k];
            used++;
        }
        if (used < 2) return input;
        for (int k = 0; k < n; k++) noise[k] /= used;
        float[] output = new float[input.length];
        float[] weights = new float[input.length];
        for (int f = 0; f < frames; f++) {
            check(cancel);
            int start = (f - 1) * hop;
            load(input, start, window, real, imag);
            fft(real, imag, false);
            // Equal gains for conjugate bins preserve a real signal.
            for (int k = 0; k <= n / 2; k++) {
                double power = real[k] * real[k] + imag[k] * imag[k];
                double gain = Math.sqrt(Math.max(MIN_GAIN * MIN_GAIN,
                    1 - SUBTRACTION * noise[k] / Math.max(power, 1e-20)));
                real[k] *= gain;
                imag[k] *= gain;
                if (k > 0 && k < n / 2) {
                    real[n-k] *= gain;
                    imag[n-k] *= gain;
                }
            }
            fft(real, imag, true);
            for (int i = 0; i < n; i++) {
                int p = start + i;
                if (p >= 0 && p < input.length) {
                    output[p] += (float)(real[i] * window[i]);
                    weights[p] += (float)(window[i] * window[i]);
                }
            }
        }
        for (int i = 0; i < output.length; i++) {
            if ((i & 4095) == 0) check(cancel);
            float value = weights[i] > 1e-8f ? output[i] / weights[i] : input[i];
            output[i] = Math.max(-1f, Math.min(1f, value));
        }
        return output;
    }

    private static void load(float[] input, int start, double[] window, double[] re, double[] im) {
        Arrays.fill(im, 0);
        for (int i = 0; i < re.length; i++) {
            int p = start + i;
            re[i] = p >= 0 && p < input.length ? input[p] * window[i] : 0;
        }
    }

    private static void fft(double[] re, double[] im, boolean inverse) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            while ((j & bit) != 0) { j ^= bit; bit >>= 1; }
            j ^= bit;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double angle = (inverse ? 2 : -2) * Math.PI / len;
            double wr = Math.cos(angle), wi = Math.sin(angle);
            for (int base = 0; base < n; base += len) {
                double r = 1, v = 0;
                for (int j = 0; j < len / 2; j++) {
                    int a = base+j, b = a+len/2;
                    double tr = r*re[b]-v*im[b], ti = r*im[b]+v*re[b];
                    re[b] = re[a]-tr; im[b] = im[a]-ti;
                    re[a] += tr; im[a] += ti;
                    double next = r*wr-v*wi;
                    v = r*wi+v*wr; r = next;
                }
            }
        }
        if (inverse) for (int i = 0; i < n; i++) { re[i] /= n; im[i] /= n; }
    }

    private static void check(AtomicBoolean cancel) throws InterruptedIOException {
        if (cancel.get() || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Cancelled");
    }

    private SpeechNoiseReduction() {}
}
