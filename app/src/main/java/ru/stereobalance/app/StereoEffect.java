package ru.stereobalance.app;

import android.media.audiofx.AudioEffect;
import android.media.audiofx.DynamicsProcessing;

/** A transparent two-channel processing chain: only the input gains are used. */
final class StereoEffect {
    private DynamicsProcessing processor;

    StereoEffect(int session, int left, int right) {
        DynamicsProcessing.Config config = new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                false, 0, false, 0, false, 0, false)
                .setInputGainByChannelIndex(0, Levels.db(left))
                .setInputGainByChannelIndex(1, Levels.db(right))
                .build();
        try {
            processor = new DynamicsProcessing(0, session, config);
            if (!processor.hasControl() || processor.getChannelCount() < 2) {
                throw new IllegalStateException("Stereo unavailable");
            }
            adjust(left, right);
            if (processor.setEnabled(true) != AudioEffect.SUCCESS || !healthy()) {
                throw new IllegalStateException("Effect not enabled");
            }
        } catch (RuntimeException ex) {
            close();
            throw ex;
        }
    }

    boolean healthy() {
        return processor != null && processor.hasControl() && processor.getEnabled();
    }

    void adjust(int left, int right) {
        float l = Levels.db(left), r = Levels.db(right);
        processor.setInputGainbyChannel(0, l);
        processor.setInputGainbyChannel(1, r);
        if (!(Math.abs(processor.getInputGainByChannelIndex(0) - l) < 0.15f
                && Math.abs(processor.getInputGainByChannelIndex(1) - r) < 0.15f)) {
            throw new IllegalStateException("Gains rejected");
        }
    }

    void close() {
        if (processor == null) return;
        try { if (processor.hasControl()) processor.setEnabled(false); } catch (RuntimeException ignored) {}
        try { processor.release(); } catch (RuntimeException ignored) {}
        processor = null;
    }
}
