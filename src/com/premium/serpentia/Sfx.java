package com.premium.serpentia;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/** Procedurally synthesized sound effects (no audio assets needed). */
final class Sfx {
    static final int SR = 44100;
    final SoundPool pool;
    final int[] eat = new int[6];
    int gold, record, die, click, tick, go, turn, deny;
    boolean on = true;

    Sfx(Context ctx) {
        pool = new SoundPool.Builder()
                .setMaxStreams(10)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        File dir = ctx.getCacheDir();
        int[] pent = {0, 2, 4, 7, 9, 12};
        for (int i = 0; i < eat.length; i++) {
            eat[i] = load(dir, "eat" + i, synthEat(659.25 * Math.pow(2, pent[i] / 12.0)));
        }
        gold = load(dir, "gold", synthArp(new double[]{1046.5, 1318.5, 1568.0, 2093.0}, 0.055, 0.55));
        record = load(dir, "record", synthArp(new double[]{523.25, 659.25, 783.99, 1046.5, 1318.5, 1568.0}, 0.085, 1.0));
        die = load(dir, "die", synthDie());
        click = load(dir, "click", synthBlip(1500, 0.05, 0.45));
        tick = load(dir, "tick", synthBlip(760, 0.14, 0.55));
        go = load(dir, "go", synthChord(new double[]{523.25, 783.99, 1046.5, 1568.0}, 0.55));
        turn = load(dir, "turn", synthBlip(420, 0.035, 0.22));
        deny = load(dir, "deny", synthDeny());
    }

    void play(int id, float vol) { play(id, vol, 1f); }

    void play(int id, float vol, float rate) {
        if (on && id != 0) pool.play(id, vol, vol, 1, 0, rate);
    }

    void release() { pool.release(); }

    // ---------------------------------------------------------------- synthesis

    static float[] buf(double sec) { return new float[(int) (sec * SR)]; }

    static void note(float[] b, double start, double dur, double f0, double f1, double amp,
                     double attack, double decay, double h2, double h3) {
        int s = (int) (start * SR), n = (int) (dur * SR);
        double ph = 0;
        int fade = (int) (0.006 * SR);
        for (int i = 0; i < n && s + i < b.length; i++) {
            double t = i / (double) SR, k = i / (double) n;
            double f = f0 + (f1 - f0) * k;
            ph += 2 * Math.PI * f / SR;
            double env = Math.min(1, t / attack) * Math.exp(-decay * t) * Math.min(1, (n - i) / (double) fade);
            double v = Math.sin(ph) + h2 * Math.sin(2 * ph) + h3 * Math.sin(3 * ph);
            b[s + i] += (float) (amp * env * v);
        }
    }

    static short[] finish(float[] b, double gain) {
        short[] o = new short[b.length];
        for (int i = 0; i < b.length; i++) o[i] = (short) (Math.tanh(b[i] * gain) * 32767 * 0.92);
        return o;
    }

    static short[] synthEat(double f) {
        float[] b = buf(0.32);
        note(b, 0.0, 0.09, f, f * 1.03, 0.45, 0.002, 20, 0.25, 0.08);
        note(b, 0.05, 0.26, f * 1.5, f * 1.5, 0.45, 0.002, 13, 0.18, 0.04);
        note(b, 0.05, 0.26, f * 3.0, f * 3.0, 0.08, 0.002, 18, 0, 0);
        return finish(b, 1.1);
    }

    static short[] synthArp(double[] fs, double step, double tail) {
        float[] b = buf(fs.length * step + tail);
        for (int i = 0; i < fs.length; i++) {
            note(b, i * step, tail, fs[i], fs[i], 0.32, 0.002, 6, 0.25, 0.06);
            note(b, i * step, tail * 0.6, fs[i] * 2, fs[i] * 2, 0.07, 0.002, 9, 0, 0);
        }
        return finish(b, 1.0);
    }

    static short[] synthDie() {
        float[] b = buf(0.9);
        note(b, 0, 0.8, 392, 46, 0.55, 0.004, 3.2, 0.5, 0.33);
        note(b, 0, 0.7, 196, 38, 0.35, 0.004, 3.8, 0.3, 0.2);
        Random r = new Random(7);
        int n = (int) (0.4 * SR);
        float lp = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) SR;
            lp += (float) ((r.nextDouble() * 2 - 1) - lp) * 0.25f;
            b[i] += (float) (lp * 0.9 * Math.exp(-8 * t));
        }
        return finish(b, 1.3);
    }

    static short[] synthBlip(double f, double dur, double amp) {
        float[] b = buf(dur + 0.01);
        note(b, 0, dur, f, f * 0.92, amp, 0.001, 4.5 / dur, 0.2, 0);
        return finish(b, 1.0);
    }

    static short[] synthChord(double[] fs, double dur) {
        float[] b = buf(dur + 0.02);
        for (double f : fs) note(b, 0, dur, f, f, 0.22, 0.003, 5, 0.2, 0.05);
        return finish(b, 1.0);
    }

    static short[] synthDeny() {
        float[] b = buf(0.22);
        note(b, 0, 0.09, 220, 200, 0.4, 0.002, 10, 0.5, 0.3);
        note(b, 0.1, 0.11, 196, 170, 0.4, 0.002, 10, 0.5, 0.3);
        return finish(b, 1.0);
    }

    int load(File dir, String name, short[] pcm) {
        try {
            File f = new File(dir, name + ".wav");
            int dataLen = pcm.length * 2;
            ByteBuffer bb = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN);
            bb.put("RIFF".getBytes()).putInt(36 + dataLen).put("WAVE".getBytes());
            bb.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
                    .putInt(SR).putInt(SR * 2).putShort((short) 2).putShort((short) 16);
            bb.put("data".getBytes()).putInt(dataLen);
            for (short s : pcm) bb.putShort(s);
            FileOutputStream fo = new FileOutputStream(f);
            fo.write(bb.array());
            fo.close();
            return pool.load(f.getAbsolutePath(), 1);
        } catch (Exception e) {
            return 0;
        }
    }
}
