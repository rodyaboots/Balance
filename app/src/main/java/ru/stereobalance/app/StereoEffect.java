package ru.stereobalance.app;

import android.media.audiofx.AudioEffect;
import android.media.audiofx.DynamicsProcessing;
import android.os.Handler;
import android.os.Looper;
import java.util.function.BooleanSupplier;

/** Independent gain with a linked limiter to preserve the stereo image. */
final class StereoEffect {
    private DynamicsProcessing processor;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int currentL, currentR, targetL, targetR;
    private boolean scheduled;
    private final BooleanSupplier routeAllowed;
    private final Runnable tick = () -> {
        scheduled=false;
        try { advance(); }
        catch (RuntimeException error) { close(); }
    };

    StereoEffect(int session, int left, int right,BooleanSupplier routeAllowed) {
        this.routeAllowed=routeAllowed;
        if (!routeAllowed.getAsBoolean()) throw new IllegalStateException("Output changed");
        currentL=Levels.allowed(left,false);
        currentR=Levels.allowed(right,false);
        DynamicsProcessing.Config config = new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                false, 0, false, 0, false, 0, true)
                .setInputGainByChannelIndex(0, Levels.db(currentL))
                .setInputGainByChannelIndex(1, Levels.db(currentR))
                .setLimiterAllChannelsTo(new DynamicsProcessing.Limiter(true,true,0,1f,80f,20f,-2f,0f))
                .build();
        try {
            processor = new DynamicsProcessing(0, session, config);
            if (!processor.hasControl() || processor.getChannelCount() < 2) {
                throw new IllegalStateException("Stereo unavailable");
            }
            write();
            if (processor.setEnabled(true) != AudioEffect.SUCCESS || !healthy()) {
                throw new IllegalStateException("Effect not enabled");
            }
            adjust(left,right);
        } catch (RuntimeException ex) {
            close();
            throw ex;
        }
    }

    boolean healthy() {
        return processor != null && processor.hasControl() && processor.getEnabled();
    }

    void adjust(int left, int right) {
        targetL=Levels.limit(left);
        targetR=Levels.limit(right);
        if (!scheduled) {
            advance();
        } else if (targetL<currentL || targetR<currentR) {
            currentL=Math.min(currentL,targetL);
            currentR=Math.min(currentR,targetR);
            write();
        }
    }

    private void advance() {
        if (processor==null) return;
        currentL=Levels.step(currentL,targetL);
        currentR=Levels.step(currentR,targetR);
        write();
        if (targetL!=currentL || targetR!=currentR) {
            scheduled=true;
            handler.postDelayed(tick,25);
        }
    }

    private void write() {
        // Ramp ticks are independent of device callbacks; check before every gain
        // write, especially if a connection changes mid-amplification.
        if (!routeAllowed.getAsBoolean()) throw new IllegalStateException("Output changed");
        float l=Levels.db(currentL), r=Levels.db(currentR);
        processor.setInputGainbyChannel(0, l);
        processor.setInputGainbyChannel(1, r);
        if (!(Math.abs(processor.getInputGainByChannelIndex(0)-l)<0.15f
                && Math.abs(processor.getInputGainByChannelIndex(1)-r)<0.15f)) {
            throw new IllegalStateException("Gains rejected");
        }
    }

    void close() {
        handler.removeCallbacks(tick);
        scheduled=false;
        if (processor==null) return;
        try { if (processor.hasControl()) processor.setEnabled(false); } catch (RuntimeException ignored) {}
        try { processor.release(); } catch (RuntimeException ignored) {}
        processor=null;
    }
}
