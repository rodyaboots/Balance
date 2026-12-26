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
    private static BalanceService active;
    static Runnable listener;
    static int message;
    static boolean running() { return active != null; }
    static boolean mixed() { return active != null && !active.sessions; }
    static void stop() { if (active != null) active.finish(0); }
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
    static boolean boosting(Output output) {
        return active!=null && active.device.same(output) && (active.left>100 || active.right>100);
    }
    static String status(Context c) {
        if (active == null) return message==0 ? null : c.getString(message);
        if (!active.sessions) return c.getString(R.string.active);
        if (!active.effects.isEmpty()) return c.getString(R.string.session_count,active.effects.size());
        return c.getString(active.rejected ? R.string.rejected : R.string.waiting_long);
    }

    static void translateNotification() {
        if (active!=null) {
            active.createChannel();
            active.refreshNotice();
        }
    }
    private void createChannel() {
        NotificationChannel channel=new NotificationChannel(CHANNEL,Language.localized(this).getString(R.string.channel),NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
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
        Context c=Language.localized(this);
        String title = c.getString(sessions ? (effects.isEmpty() ? R.string.waiting : R.string.player_balance) : R.string.bt_balance);
        return new Notification.Builder(this, CHANNEL)
                .setContentTitle(title).setContentText(c.getString(R.string.notification_levels,device.displayName(c),left,right))
                .setSmallIcon(R.drawable.notice).setContentIntent(open)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null, c.getString(R.string.off), end).build())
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
        if (!sessions && effects.isEmpty()) finish(R.string.no_effect);
        else if (removed) { refreshNotice(); changed(); }
    }

    private final Runnable check = new Runnable() {
        @Override public void run() {
            if (active != BalanceService.this) return;
            if (!device.same(Output.read(audio))) { finish(R.string.changed); return; }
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
                finish(R.string.disconnected);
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
            finish(0);
            return START_NOT_STICKY;
        }
        if (active == this) return START_NOT_STICKY;
        audio = getSystemService(AudioManager.class);
        device = Output.read(audio);
        sessions = intent.getBooleanExtra("sessions", false);
        boolean boost = intent.getBooleanExtra("boost",false);
        left = Levels.allowed(intent.getIntExtra("left",100),boost);
        right = Levels.allowed(intent.getIntExtra("right",100),boost);
        rejected = false;
        try {
            createChannel();
            startForeground(NOTICE, notification());
            if (!device.bluetooth || intent.getIntExtra("id", -1) != device.deviceId) {
                finish(R.string.select_bt);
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
            message = 0;
            changed();
            recheck();
        } catch (RuntimeException ex) {
            finish(sessions ? R.string.session_error : R.string.no_effect);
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
    private void finish(int reason) {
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
