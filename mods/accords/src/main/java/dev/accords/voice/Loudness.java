package dev.accords.voice;

import java.util.Arrays;

/**
 * Decides whether somebody is talking and how far it carries. Voice chat sends 20 ms of sound at a time. Loudness alone is not enough:
 * with the microphone turned up, clicking keys, breathing and the room are as loud as quiet talking. So the sound also has to be a
 * voice (the vocal cords repeat the same wave 75 to 400 times a second, a click or a breath does not), and louder than what
 * the same microphone picks up between the words.
 */
public final class Loudness {

    static final int PACKETS = 10;
    static final int LOUD_PACKETS = 7;
    /** This many of the last 10 packets have to be a voice. */
    static final int VOICED_PACKETS = 6;
    /** How much of the wave has to repeat; 1 is a perfect copy. */
    static final double REPEATS = 0.75;
    /** How many decibels a voice has to be above the background. */
    static final double ABOVE_BACKGROUND = 10;
    /** Quieter than any setting: nothing was heard. */
    public static final double SILENCE = -127;

    /** 48 kHz sound is looked at in 8 kHz: a sixth of the work, and the pitch of a voice is far below that. */
    private static final int STEP = 6;
    private static final int SHORTEST = 8000 / 400, LONGEST = 8000 / 75;

    private final double[] recent = new double[PACKETS];
    private final boolean[] voiced = new boolean[PACKETS];
    private int next;
    /** The background of this microphone: falls at once, rises 3 decibels a second. */
    private double background = Double.NaN;
    private float[] before = new float[0];

    public Loudness() {
        reset();
    }

    /** The end of a sentence. What is known about the background stays. */
    public void reset() {
        Arrays.fill(recent, SILENCE);
        Arrays.fill(voiced, false);
        before = new float[0];
    }

    /** Adds one packet. Returns how loud the talking is right now (what 7 of the last 10 packets reach), or SILENCE if it isn't talking. */
    public double add(short[] sound) {
        double level = decibels(sound);
        background = Double.isNaN(background) ? level : Math.max(-70, Math.min(level, background + 0.06));
        recent[next] = level;
        voiced[next] = isVoice(sound);
        next = (next + 1) % PACKETS;
        int voices = 0;
        for (boolean v : voiced) {
            voices += v ? 1 : 0;
        }
        double[] sorted = recent.clone();
        Arrays.sort(sorted);
        double talking = sorted[PACKETS - LOUD_PACKETS];
        return voices >= VOICED_PACKETS && talking >= background + ABOVE_BACKGROUND ? talking : SILENCE;
    }

    /** True when the sound of this packet and the one before repeats itself at the pitch of a voice. */
    private boolean isVoice(short[] sound) {
        int n = sound == null ? 0 : sound.length / STEP;
        float[] now = new float[n];
        for (int i = 0; i < n; i++) {
            float sum = 0;
            for (int j = 0; j < STEP; j++) {
                sum += sound[i * STEP + j];
            }
            now[i] = sum / STEP;
        }
        float[] wave = Arrays.copyOf(before, before.length + n);
        System.arraycopy(now, 0, wave, before.length, n);
        before = now;
        int length = wave.length - LONGEST;
        if (length < LONGEST) {
            return false;
        }
        double mean = 0;
        for (float v : wave) {
            mean += v / wave.length;
        }
        for (int i = 0; i < wave.length; i++) {
            wave[i] -= (float) mean;
        }
        double own = 1;
        for (int i = 0; i < length; i++) {
            own += wave[i] * wave[i];
        }
        for (int lag = SHORTEST; lag <= LONGEST; lag++) {
            double both = 0, other = 1;
            for (int i = 0; i < length; i++) {
                both += wave[i] * wave[i + lag];
                other += wave[i + lag] * wave[i + lag];
            }
            if (both > 0 && both * both >= REPEATS * REPEATS * own * other) {
                return true;
            }
        }
        return false;
    }

    /** The average loudness of a piece of sound: 0 for the loudest possible one, -127 for silence. */
    public static double decibels(short[] sound) {
        if (sound == null || sound.length == 0) {
            return SILENCE;
        }
        double sum = 0;
        for (short s : sound) {
            double v = s / 32768.0;
            sum += v * v;
        }
        double level = Math.sqrt(sum / sound.length);
        return level <= 0 ? SILENCE : Math.max(SILENCE, 20 * Math.log10(level));
    }

    /** How many blocks away it is heard; 0 = not at all. */
    public static int blocks(double decibels, int quietest, int loudest, int range) {
        if (decibels < quietest || range <= 0) {
            return 0;
        }
        double share = loudest <= quietest ? 1 : Math.min(1, (decibels - quietest) / (loudest - quietest));
        return Math.max(1, (int) Math.round(range * (0.25 + 0.75 * share)));
    }
}
