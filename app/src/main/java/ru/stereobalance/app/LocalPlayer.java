package ru.stereobalance.app;

import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.net.Uri;
import java.io.IOException;

/** All audio originates from the bundled comparison clip or a user-picked document. */
final class LocalPlayer {
    static final int NONE=-1, LEFT=0, RIGHT=1, BOTH=2, FILE=3;
    private final MainActivity ui;
    private final AudioManager audio;
    private final AudioFocusRequest focus;
    private final AudioFocusRequest briefFocus;
    private AudioFocusRequest held;
    private MediaPlayer p;
    private boolean ready, requireHeadphones, unavailable;
    private Output opening;
    private StereoEffect fileBoost;
    private int shownL=100, shownR=100;
    private boolean scheduled;
    private final Runnable previewTick=()->{ scheduled=false; previewStep(); };
    private final Runnable health=this::checkSession;

    private int mode=NONE;
    LocalPlayer(MainActivity host, AudioManager am) {
        ui=host;
        audio=am;
        focus=request(AudioManager.AUDIOFOCUS_GAIN);
        briefFocus=request(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
    }

    private AudioFocusRequest request(int type) {
        return new AudioFocusRequest.Builder(type).setAudioAttributes(Output.MEDIA)
                .setOnAudioFocusChangeListener(change -> {
                    if (change < 0) {
                        if (mode == FILE && ready) pause();
                        else stop();
                    }
                }).build();
    }

    int current() { return mode; }
    boolean playing() {
        try { return p != null && ready && p.isPlaying(); }
        catch (RuntimeException e) { return false; }
    }
    boolean loading() { return p != null && !ready; }

    void adjust() {
        if (!ready || p==null) return;
        if (!routeValid()) { stop(); return; }
        boolean mixed=BalanceService.mixed();
        if (mode!=FILE) {
            if (!scheduled || mixed || ui.level[0]<shownL || ui.level[1]<shownR) previewStep();
            return;
        }
        try {
            int l=ui.level[0],r=ui.level[1];
            if (mixed || (l<=100 && r<=100)) closeEffect();
            // The player handles attenuation; only the excess is applied in the session.
            if (!mixed && unavailable) p.setVolume(Levels.fileFallback(l,r),Levels.fileFallback(r,l));
            else p.setVolume(Levels.file(l,mixed),Levels.file(r,mixed));
            if (!mixed && (l>100 || r>100) && !unavailable) {
                try {
                    int session=p.getAudioSessionId();
                    if (session<=0) throw new IllegalStateException("Missing session");
                    if (fileBoost==null) {
                        fileBoost=new StereoEffect(session,Math.max(100,l),Math.max(100,r),this::routeValid);
                        ui.handler.postDelayed(health,250);
                    } else fileBoost.adjust(Math.max(100,l),Math.max(100,r));
                } catch (RuntimeException e) { unsupported(); }
            }
        } catch (RuntimeException e) { fail(); }
    }

    private void previewStep() {
        boolean wasPending=scheduled;
        if (!ready || p==null || mode==FILE) return;
        if (!routeValid()) { stop(); return; }
        boolean mixed=BalanceService.mixed();
        if (mixed) {
            shownL=shownR=100;
        } else {
            shownL=wasPending ? Math.min(shownL,ui.level[0]) : Levels.step(shownL,ui.level[0]);
            shownR=wasPending ? Math.min(shownR,ui.level[1]) : Levels.step(shownR,ui.level[1]);
        }
        try {
            p.setVolume(Levels.preview(shownL,mode!=RIGHT,mixed),Levels.preview(shownR,mode!=LEFT,mixed));
        } catch (RuntimeException ex) { fail(); return; }
        if (!mixed && !scheduled && (ui.level[0]!=shownL || ui.level[1]!=shownR)) {
            scheduled=true;
            ui.handler.postDelayed(previewTick,25);
        }
    }

    private void checkSession() {
        if (fileBoost==null) return;
        if (!routeValid()) { stop(); return; }
        try {
            if (fileBoost.healthy()) { ui.handler.postDelayed(health,650); return; }
        } catch (RuntimeException ignored) {}
        unsupported();
    }
    private void unsupported() {
        closeEffect();
        unavailable=true;
        if (!routeValid()) { stop(); return; }
        // If a session processor is rejected, cap both channels together.  A
        // common reduction preserves the saved balance instead of clipping the
        // louder side independently. No second processing when global mix is on.
        try {
            int l=ui.level[0],r=ui.level[1];
            if (BalanceService.mixed()) p.setVolume(1f,1f);
            else p.setVolume(Levels.fileFallback(l,r),Levels.fileFallback(r,l));
        } catch (RuntimeException e) { fail(); return; }
        ui.note(ui.getString(R.string.boost_failed));
    }
    void closeEffect() {
        ui.handler.removeCallbacks(health);
        if (fileBoost!=null) fileBoost.close();
        fileBoost=null;
    }

    void start(int target, Uri uri, Output expected) {
        if (expected==null || !expected.same(Output.read(ui))) { stop(); ui.note(ui.getString(R.string.select_output)); return; }
        if (target==FILE && mode==FILE && ready && expected.same(opening)) {
            if (playing()) { pause(); return; }
            if (obtain(focus)) begin();
            return;
        }
        stop();
        opening=expected; requireHeadphones=expected.headphones;
        if (!routeValid()) { stop(); return; }
        mode=target;
        p = new MediaPlayer();
        try {
            p.setAudioAttributes(Output.MEDIA);
            p.setOnCompletionListener(mp -> {
                if (mp != p) return;
                if (mode == FILE) {
                    abandon();
                    closeEffect();
                    ui.playState();
                } else stop();
            });
            p.setOnErrorListener((mp,what,extra) -> { if (mp==p) fail(); return true; });
            p.setOnPreparedListener(mp -> {
                if (mp != p) return;
                if (!routeValid()) { stop(); return; }
                ready=true;
                watchRoute();
                if (obtain(mode==FILE ? focus : briefFocus)) begin();
                else stop();
            });
            if (mode==FILE) {
                p.setDataSource(ui,uri);
            } else {
                try (AssetFileDescriptor sound = ui.getResources().openRawResourceFd(R.raw.compare)) {
                    p.setDataSource(sound.getFileDescriptor(), sound.getStartOffset(), sound.getLength());
                }
            }
            p.prepareAsync();
            ui.playState();
        } catch (IOException | RuntimeException e) { fail(); }
    }
    // Some devices reject route notifications until a data source is prepared.
    private void watchRoute() {
        try {
            p.addOnRoutingChangedListener(router -> {
                if (router == p && playing() && !routeValid()) {
                    stop();
                    ui.note(ui.getString(R.string.select_output));
                }
            },ui.handler);
        } catch (RuntimeException ignored) {
            // The device callback and the route poll remain active.
        }
    }
    private boolean routeValid() {
        if (opening==null || !opening.same(Output.read(ui))) return false;
        if (p!=null && ready && playing()) {
            try {
                AudioDeviceInfo actual=p.getRoutedDevice();
                if (actual!=null && (requireHeadphones ?
                        !Output.isHeadphones(actual) || actual.getId()!=opening.deviceId : Output.isHeadphones(actual))) return false;
            } catch (RuntimeException ignored) {}
        }
        return true;
    }
    private void begin() {
        if (!routeValid()) { stop(); ui.note(ui.getString(R.string.select_output)); return; }
        adjust();
        if (p == null) return;
        try { p.start(); if (!routeValid()) { stop(); return; } ui.playState(); }
        catch (RuntimeException e) { fail(); }
    }
    private boolean obtain(AudioFocusRequest r) {
        if (held == r) return true;
        abandon();
        if (audio.requestAudioFocus(r) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            held = r;
            return true;
        }
        ui.note(ui.getString(R.string.busy));
        return false;
    }
    private void abandon() {
        if (held!=null) {
            audio.abandonAudioFocusRequest(held);
            held=null;
        }
    }
    void pause() {
        if (!ready || mode != FILE) { stop(); return; }
        try { if (playing()) p.pause(); }
        catch (RuntimeException e) { stop(); return; }
        abandon();
        closeEffect();
        ui.playState();
    }
    int duration() {
        try { return (mode == FILE && ready) ? Math.max(0,p.getDuration()) : 0; }
        catch (RuntimeException e) { return 0; }
    }
    int position() {
        try { return (mode == FILE && ready) ? p.getCurrentPosition() : 0; }
        catch (RuntimeException e) { return 0; }
    }
    void seek(int ms) {
        try { if (mode == FILE && ready) p.seekTo(ms); }
        catch (RuntimeException ignored) {}
    }
    private void fail() {
        stop();
        ui.note(ui.getString(R.string.play_failed));
    }
    void stop() {
        ui.handler.removeCallbacks(previewTick);
        scheduled=unavailable=false;
        shownL=shownR=100;
        closeEffect();
        MediaPlayer old = p;
        p=null;
        mode=NONE;
        ready=false;
        abandon();
        if (old != null) {
            old.release();
            ui.playState();
        }
    }
}
