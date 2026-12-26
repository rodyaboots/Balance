package ru.stereobalance.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * Bridges only a configuration change, never process death or a normal reopen.
 * Watch the previously selected headphone route continuously while its activity is
 * recreated, so a new connection cannot inherit a one-session boost grant.
 */
final class RouteCarry {
    final Output output;
    final boolean approved;
    private final Context app;
    private final AudioManager audio;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Output.Watch selection;
    private boolean valid,registered,listening,closed,routeLost;
    private final Runnable expiry=()->invalidate(false);
    private final AudioDeviceCallback devices=new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) { check(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
            for (AudioDeviceInfo d:removed) if (d.getId()==output.deviceId) { invalidate(true); return; }
            check();
        }
    };
    private final BroadcastReceiver noisy=new BroadcastReceiver() {
        @Override public void onReceive(Context c,Intent i) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) invalidate(true);
        }
    };

    RouteCarry(Context context,Output output,boolean approved,boolean alreadySuppressed) {
        this.app=context.getApplicationContext();
        this.audio=app.getSystemService(AudioManager.class);
        this.output=output;
        this.approved=approved;
        if (alreadySuppressed || !output.headphones || !output.same(Output.read(app))) { invalidate(true); return; }
        try {
            audio.registerAudioDeviceCallback(devices,handler); listening=true;
            IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            if (Build.VERSION.SDK_INT>=33) app.registerReceiver(noisy,f,Context.RECEIVER_NOT_EXPORTED);
            else app.registerReceiver(noisy,f);
            registered=true;
            selection=new Output.Watch(app,this::check);
            if (closed) { selection.close(); return; }
            valid=output.same(Output.read(app));
            if (!valid) { invalidate(true); return; }
            // Avoid leaking an observer if Android never finishes the recreation.
            handler.postDelayed(expiry,10000);
        } catch (RuntimeException ignored) { invalidate(true); }
    }
    boolean matches(Output current) {
        if (!closed && valid && (!output.same(current) || !output.same(Output.read(app)))) invalidate(true);
        return !closed && valid;
    }
    private void check() {
        if (!closed && !output.same(Output.read(app))) invalidate(true);
    }
    boolean suppressed(Output current) { return routeLost && output.same(current); }
    private void invalidate(boolean lost) {
        if (closed) return;
        valid=false; routeLost=lost;
        close();
        if (BalanceService.runningFor(output) || BalanceService.startingFor(output)) BalanceService.stop();
        if (output.temporary) Output.forgetTemporary();
    }
    void close() {
        if (closed) return;
        closed=true; handler.removeCallbacksAndMessages(null);
        if (selection!=null) selection.close();
        if (registered) try { app.unregisterReceiver(noisy); } catch (RuntimeException ignored) {}
        if (listening) try { audio.unregisterAudioDeviceCallback(devices); } catch (RuntimeException ignored) {}
    }
}
