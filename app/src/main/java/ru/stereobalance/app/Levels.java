package ru.stereobalance.app;

final class Levels {
    static final int UNITY=100, MAX=300;
    static int limit(int percent) { return Math.max(0, Math.min(MAX, percent)); }
    static int allowed(int percent, boolean boost) {
        return Math.min(limit(percent),boost ? MAX : UNITY);
    }
    // Preserve the v1 calibration up to unity. Above unity, 300% means exactly 3x.
    static float linear(int percent) {
        float x = limit(percent) / 100f;
        return percent <= UNITY ? x*x : x;
    }

    static float db(int percent) {
        return percent <= 0 ? -96f : (float)(20.0 * Math.log10(linear(percent)));
    }

    // One upward gain step every 25ms. Reductions never wait for the ramp.
    static int step(int from, int to) {
        return Math.min(limit(to), Math.max(UNITY, from)+5);
    }

    // The test WAV has 3x the original amplitude, with room for its peaks.
    // The system mixer performs the gain when it is already active.
    static float preview(int percent, boolean selected, boolean mixed) {
        if (!selected) return 0f;
        return (mixed ? 1f : linear(percent))/3f;
    }

    static float file(int percent, boolean mixed) {
        return mixed ? 1f : Math.min(1f,linear(percent));
    }
}
