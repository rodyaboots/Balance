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
    // A start intent is only a wake-up. The mutable request lives on the main looper
    // and is invalidated on route change, cancellation, timeout, or process death.
    private static long sequence;
    private static Ticket pending;
    private static class Ticket {
        long id;
        Output output;
        boolean boostApproved;
    }
    static boolean running() { return active!=null; }
    static boolean runningFor(Output o) { return active!=null && active.device.same(o); }
    static boolean startingFor(Output o) { return pending!=null && pending.output.same(o); }
    static boolean mixed() { return active != null && !active.sessions; }
    static void stop() { pending=null; if (active!=null) active.finish(0); }
    // A queued launch has not yet registered its own route callbacks. Do not carry
    // a temporary boost approval across that uncovered interval after Activity stops.
    static void relockPending() {
        if (pending!=null) pending.boostApproved=false;
    }
    static void request(Context c,Output o,boolean approved) {
        Ticket t=new Ticket(); t.id=++sequence; t.output=o; t.boostApproved=approved;
        pending=t; message=0;
        try {
            c.startForegroundService(new Intent(c,BalanceService.class).putExtra("request",t.id));
            new Handler(Looper.getMainLooper()).postDelayed(()->{
                if (pending==t) { pending=null; message=R.string.start_fail; changed(); }
            },5000);
        } catch (RuntimeException ex) { pending=null; message=R.string.start_fail; changed(); }
    }
    static void change(Output output, int left, int right,boolean approved) {
        if (startingFor(output)) pending.boostApproved=approved;
        if (runningFor(output)) {
            boolean relock=(active.left>100 && left<active.left) || (active.right>100 && right<active.right);
            active.left=left; active.right=right;
            if (relock) {
                active.handler.removeCallbacks(active.update); active.update.run(); return;
            }
            if (!active.updateQueued) {
                active.updateQueued=true;
                active.handler.postDelayed(active.update,20);
            }
        }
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
    private Output.Watch selection;
    private int left, right;
    private long run;
    private boolean sessions, registered, listening, rejected, updateQueued;
    private final Map<Integer,StereoEffect> effects = new HashMap<>();
    private static void changed() { if (listener != null) listener.run(); }

    private Notification notification() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), flags);
        PendingIntent end = PendingIntent.getService(this, 2, new Intent(this, BalanceService.class).setAction(END)
                .setData(android.net.Uri.parse("balance:stop/"+run)).putExtra("run",run),flags);
        Context c=Language.localized(this);
        String title = c.getString(sessions ? (effects.isEmpty() ? R.string.waiting : R.string.player_balance) : R.string.bt_balance);
        return new Notification.Builder(this, CHANNEL)
                .setContentTitle(title).setContentText(c.getString(R.string.notification_levels,device.displayName(c),
                        Math.round(100f*Levels.linear(left)),Math.round(100f*Levels.linear(right))))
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

    private boolean routeMatches() { return device!=null && device.headphones && device.same(Output.read(this)); }
    private final Runnable update = () -> {
        updateQueued = false;
        if (active == this) {
            if (!device.same(Output.read(this))) { finish(R.string.changed); return; }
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
            if (!device.same(Output.read(BalanceService.this))) { finish(R.string.changed); return; }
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
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] devices) {
            if (active==BalanceService.this) for (AudioDeviceInfo d:devices) if (device.deviceId==d.getId()) {
                finish(R.string.disconnected); return;
            }
            recheck();
        }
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
                    if (!device.same(Output.read(BalanceService.this))) { recheck(); return; }
                    effects.put(id, new StereoEffect(id, left, right,BalanceService.this::routeMatches));
                    rejected = false;
                } else return;
            } catch (RuntimeException ex) { rejected = true; }
            refreshNotice();
            changed();
        }
    };

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent!=null && END.equals(intent.getAction())) {
            if (active==this && intent.getLongExtra("run",-1)==run) {
                device.setExternal(this,false); finish(0);
            } else if (active==null) stopSelfResult(startId);
            return START_NOT_STICKY;
        }
        long id=intent==null?-1:intent.getLongExtra("request",-1);
        Ticket t=pending;
        boolean valid=t!=null && id==t.id;
        if (active==this) return START_NOT_STICKY;
        audio=getSystemService(AudioManager.class);
        device=Output.read(this);
        run=id;
        rejected=false;
        left=right=100;
        try {
            // Satisfy the foreground start deadline even if the request was just cancelled.
            createChannel();
            startForeground(NOTICE,notification());
            if (!valid) {
                stopForeground(STOP_FOREGROUND_REMOVE); stopSelfResult(startId);
                return START_NOT_STICKY;
            }
            pending=null;
            if (!device.headphones || !device.same(t.output)) { finish(R.string.select_bt); return START_NOT_STICKY; }
            Profile profile=device.load(this);
            if (!profile.external) { finish(0); return START_NOT_STICKY; }
            sessions=profile.sessions;
            // Revalidate standing auto-boost consent at the actual service start. A
            // stale or anonymous route never receives persisted above-unity gain.
            boolean auto=device.stableIdentity && profile.boost && profile.autoBoost;
            // Compute both targets once from the latest persisted profile. In particular,
            // when a queued start lost its temporary approval, recalculate with the
            // safe master and channel limits instead of clamping stale amplified results.
            boolean approved=auto || t.boostApproved;
            left=profile.effective(0,approved);
            right=profile.effective(1,approved);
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
            selection=new Output.Watch(this,this::recheck);
            if (!device.same(Output.read(this))) { finish(R.string.changed); return START_NOT_STICKY; }
            if (!sessions) effects.put(0, new StereoEffect(0, left, right,this::routeMatches));
            active = this;
            message = 0;
            changed();
            refreshNotice(); recheck();
        } catch (RuntimeException ex) {
            if (pending==t) pending=null;
            finish(sessions ? R.string.session_error : R.string.no_effect);
        }
        return START_NOT_STICKY;
    }

    private void clear() {
        handler.removeCallbacksAndMessages(null);
        updateQueued = false;
        for (StereoEffect processor : effects.values()) processor.close();
        effects.clear();
        if (selection!=null) { selection.close(); selection=null; }
        if (registered) { unregisterReceiver(receiver); registered = false; }
        if (listening) { audio.unregisterAudioDeviceCallback(deviceCallback); listening = false; }
        if (active == this) active = null;
    }
    private void finish(int reason) {
        if (device!=null && device.temporary && (reason==R.string.changed || reason==R.string.disconnected))
            Output.forgetTemporary();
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
