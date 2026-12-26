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
    private boolean ready, requireBt;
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
        boolean mix=BalanceService.mixed();
        try {
            p.setVolume(Levels.player(ui.level[0],mode!=RIGHT,mix),
                    Levels.player(ui.level[1],mode!=LEFT,mix));
        } catch (RuntimeException e) { fail(); }
    }

    void start(int target, Uri uri, boolean bt) {
        if (target==FILE && mode==FILE && ready) {
            if (playing()) { pause(); return; }
            if (obtain(focus)) begin();
            return;
        }
        stop();
        requireBt=bt;
        mode=target;
        p = new MediaPlayer();
        try {
            p.setAudioAttributes(Output.MEDIA);
            p.setOnCompletionListener(mp -> {
                if (mp != p) return;
                if (mode == FILE) {
                    abandon();
                    ui.playState();
                } else stop();
            });
            p.setOnErrorListener((mp,what,extra) -> { if (mp==p) fail(); return true; });
            p.setOnPreparedListener(mp -> {
                if (mp != p) return;
                ready=true;
                if (requireBt) watchRoute();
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
                if (router == p && requireBt && playing()) {
                    AudioDeviceInfo actual=router.getRoutedDevice();
                    if (actual != null && !Output.isBt(actual)) {
                        stop();
                        ui.note("Выберите наушники как аудиовыход.");
                    }
                }
            },ui.handler);
        } catch (RuntimeException ignored) {
            // The device callback and the route poll remain active.
        }
    }
    private void begin() {
        if (requireBt && !Output.read(audio).bluetooth) { stop(); ui.note("Наушники отключены."); return; }
        adjust();
        if (p == null) return;
        try { p.start(); ui.playState(); }
        catch (RuntimeException e) { fail(); }
    }
    private boolean obtain(AudioFocusRequest r) {
        if (held == r) return true;
        abandon();
        if (audio.requestAudioFocus(r) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            held = r;
            return true;
        }
        ui.note("Воспроизведение занято другим приложением.");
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
        ui.note("Не удалось воспроизвести звук. Проверьте аудиовыход или формат файла.");
    }
    void stop() {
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
