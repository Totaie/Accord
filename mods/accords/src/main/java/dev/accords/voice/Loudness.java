package dev.accords.voice;

/**
 * Decides whether somebody is talking and how far it carries. Voice chat sends 20 ms of sound at a time. A key press or
 * a bump is over in a few of those, so most of the last fifth of a second has to be loud enough before it counts.
 */
public final class Loudness {

    static final int PACKETS = 10;
    static final int LOUD_PACKETS = 7;
    /** Quieter than any setting: nothing was heard. */
    public static final double SILENCE = -127;

    private final double[] recent = new double[PACKETS];
    private int next;

    public Loudness() {
        reset();
    }

    public void reset() {
        java.util.Arrays.fill(recent, SILENCE);
    }

    /** Adds one packet. Returns how loud the talking is right now: what at least 7 of the last 10 packets reach. */
    public double add(double decibels) {
        recent[next] = decibels;
        next = (next + 1) % PACKETS;
        double[] sorted = recent.clone();
        java.util.Arrays.sort(sorted);
        return sorted[PACKETS - LOUD_PACKETS];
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
