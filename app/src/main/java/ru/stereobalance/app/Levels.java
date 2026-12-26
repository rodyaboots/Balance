package ru.stereobalance.app;

final class Levels {
    static final int UNITY=100, MAX=300, MASTER_MIN=50;
    static int limit(int percent) { return Math.max(0, Math.min(MAX, percent)); }
    static int allowed(int percent, boolean boost) {
        return Math.min(limit(percent),boost ? MAX : UNITY);
    }
    static int masterLimit(int percent) { return Math.max(MASTER_MIN,Math.min(MAX,percent)); }
    static int masterAllowed(int percent,boolean boost) {
        return Math.min(masterLimit(percent),boost?MAX:UNITY);
    }

    /**
     * Combine stored channel settings and the master volume as physical amplitude gains.
     * The channel scale is intentionally nonlinear below unity, while master 50% means
     * half amplitude (-6 dB). Limit the COMMON multiplier by the louder channel's
     * headroom to preserve stereo balance instead of clipping the two targets individually.
     * Return the nearest integer on the established channel scale for all audio engines.
     */
    static int combined(int left,int right,int master,int side,boolean boost) {
        int l=allowed(left,boost),r=allowed(right,boost),m=masterAllowed(master,boost);
        // Existing profiles keep exactly their old effective values at default unity.
        if (m==UNITY) return side==0?l:r;
        double gl=linear(l),gr=linear(r);
        double peak=Math.max(gl,gr);
        if (peak==0d) return 0;
        double cap=boost?3d:1d;
        double common=Math.min(m/100d,cap/peak);
        double gain=(side==0?gl:gr)*common;
        double percent=gain<=1d?Math.sqrt(gain)*UNITY:gain*UNITY;
        return allowed((int)Math.round(percent),boost);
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

    // When the local file's session effect is unavailable, the platform's player
    // can attenuate only. Normalize the pair by a COMMON peak, not by clipping
    // each channel to unity: the desired stereo balance is retained at lower gain.
    static float fileFallback(int side,int other) {
        float gain=linear(side);
        return gain/Math.max(1f,Math.max(gain,linear(other)));
    }
}
