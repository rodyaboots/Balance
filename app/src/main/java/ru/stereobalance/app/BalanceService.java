package ru.stereobalance.app;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.audiofx.AudioEffect;
import android.os.*;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Runs in the activity process. All callbacks and state transitions are on the
 * main looper. No audio capture, device pairing, boot receiver or auto-restart.
 */
public final class BalanceService extends Service {
    private static final String CHANNEL = "correction";
    private static final String END = "ru.stereobalance.app.END";
    private static final int NOTICE = 42;
    static final String NO_EFFECT = "Android не разрешил общую коррекцию. Попробуйте режим «По плеерам» или системный баланс.";
    private static BalanceService active;
    static Runnable listener;
    static String message;
    static boolean running() { return active != null; }
    static boolean mixed() { return active != null && !active.sessions; }
    static void stop() { if (active != null) active.finish(null); }
    static void change(Output output, int left, int right) {
        if (active != null && active.device.same(output)) {
            active.left = left;
            active.right = right;
            // Coalesce events without postponing feedback until the user lifts a finger.
            if (!active.updateQueued) {
                active.updateQueued = true;
                active.handler.postDelayed(active.update, 20);
            }
        }
    }
    static String status() {
        if (active == null) return message;
        if (!active.sessions) return "Эффект включён. Если звук не меняется, выберите другой режим.";
        if (!active.effects.isEmpty()) return "Подключено аудиосеансов: " + active.effects.size();
        return active.rejected ? "Плеер отклонил эффект. Попробуйте системный баланс."
                : "Ожидание плеера. Заново откройте музыку в совместимом приложении.";
    }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private Output device;
    private int left, right;
    private boolean sessions, registered, listening, rejected, updateQueued;
    private final Map<Integer,StereoEffect> effects = new HashMap<>();
    private static void changed() { if (listener != null) listener.run(); }

    private Notification notification() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), flags);
        PendingIntent end = PendingIntent.getService(this, 2, new Intent(this, BalanceService.class).setAction(END), flags);
        String title = sessions ? (effects.isEmpty() ? "Ожидание плеера" : "Баланс плеера") : "Баланс Bluetooth";
        return new Notification.Builder(this, CHANNEL)
                .setContentTitle(title).setContentText(device.name + "  ·  Л " + left + "%   П " + right + "%")
                .setSmallIcon(R.drawable.notice).setContentIntent(open)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null, "Выключить", end).build())
                .build();
    }

    private final Runnable postNotice = () -> {
        if (active == this) {
            try { getSystemService(NotificationManager.class).notify(NOTICE, notification()); }
            catch (RuntimeException ignored) {}
        }
    };
    private void refreshNotice() {
        handler.removeCallbacks(postNotice);
        handler.postDelayed(postNotice, 320);
    }

    private final Runnable update = () -> {
        updateQueued = false;
        if (active == this) {
            checkEffects(true);
            if (active == this) refreshNotice();
        }
    };
    private void checkEffects(boolean apply) {
        Iterator<StereoEffect> it = effects.values().iterator();
        boolean removed = false;
        while (it.hasNext()) {
            StereoEffect processor = it.next();
            try {
                if (!processor.healthy()) throw new IllegalStateException();
                if (apply) processor.adjust(left, right);
            } catch (RuntimeException bad) {
                processor.close();
                it.remove();
                removed = true;
            }
        }
        if (!sessions && effects.isEmpty()) finish(NO_EFFECT);
        else if (removed) { refreshNotice(); changed(); }
    }

    private final Runnable check = new Runnable() {
        @Override public void run() {
            if (active != BalanceService.this) return;
            if (!device.same(Output.read(audio))) { finish("Аудиовыход изменился. Коррекция выключена."); return; }
            checkEffects(false);
            if (active == BalanceService.this) handler.postDelayed(this, 2000);
        }
    };
    private void recheck() {
        handler.removeCallbacks(check);
        if (active == this) handler.post(check);
    }
    private final AudioDeviceCallback deviceCallback = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] devices) { recheck(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] devices) { recheck(); }
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (active != BalanceService.this || intent == null) return;
            String action = intent.getAction();
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(action)) {
                finish("Гарнитура отключена. Коррекция выключена.");
                return;
            }
            if (!sessions) return;
            try {
                int id = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1);
                String pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME);
                if (id <= 0 || pkg == null || pkg.isEmpty() || pkg.equals(getPackageName())) return;
                if (AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(action)) {
                    StereoEffect old = effects.remove(id);
                    if (old != null) old.close();
                } else if (AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(action)) {
                    if (effects.containsKey(id) || effects.size() >= 8) return;
                    if (!device.same(Output.read(audio))) { recheck(); return; }
                    effects.put(id, new StereoEffect(id, left, right));
                    rejected = false;
                } else return;
            } catch (RuntimeException ex) { rejected = true; }
            refreshNotice();
            changed();
        }
    };

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || END.equals(intent.getAction())) {
            finish(null);
            return START_NOT_STICKY;
        }
        if (active == this) return START_NOT_STICKY;
        audio = getSystemService(AudioManager.class);
        device = Output.read(audio);
        sessions = intent.getBooleanExtra("sessions", false);
        left = device.read(this, 0);
        right = device.read(this, 1);
        rejected = false;
        try {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Коррекция звука", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
            startForeground(NOTICE, notification());
            if (!device.bluetooth || intent.getIntExtra("id", -1) != device.deviceId) {
                finish("Выберите Bluetooth-наушники для воспроизведения.");
                return START_NOT_STICKY;
            }
            IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            if (sessions) {
                filter.addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);
                filter.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            else registerReceiver(receiver, filter);
            registered = true;
            audio.registerAudioDeviceCallback(deviceCallback, handler);
            listening = true;
            if (!sessions) effects.put(0, new StereoEffect(0, left, right));
            active = this;
            message = null;
            changed();
            recheck();
        } catch (RuntimeException ex) {
            finish(sessions ? "Не удалось запустить режим плееров." : NO_EFFECT);
        }
        return START_NOT_STICKY;
    }

    private void clear() {
        handler.removeCallbacksAndMessages(null);
        updateQueued = false;
        for (StereoEffect processor : effects.values()) processor.close();
        effects.clear();
        if (registered) { unregisterReceiver(receiver); registered = false; }
        if (listening) { audio.unregisterAudioDeviceCallback(deviceCallback); listening = false; }
        if (active == this) active = null;
    }
    private void finish(String reason) {
        clear();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        message = reason;
        changed();
    }
    @Override public void onDestroy() {
        if (active == this) {
            clear();
            changed();
        }
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
