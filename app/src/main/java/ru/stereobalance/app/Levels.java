package ru.stereobalance.app;

final class Levels {
    static int limit(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    // Square law for fine adjustments at the low end. No gain above unity.
    static float linear(int percent) {
        float x = limit(percent) * .01f;
        return x * x;
    }

    static float db(int percent) {
        return percent <= 0 ? -96f : (float)(20.0 * Math.log10(linear(percent)));
    }

    static float player(int percent, boolean selected, boolean mixed) {
        if (!selected) return 0f;
        return mixed ? 1f : linear(percent);
    }
}
