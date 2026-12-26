package ru.stereobalance.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static ru.stereobalance.app.Ui.*;

/** Read-only view of the app's headphone profiles, not the Android paired-device list. */
final class DeviceProfiles {
    private DeviceProfiles() {}

    static void show(Activity host, Output active, Runnable openBluetoothSettings) {
        if (host.isFinishing() || host.isDestroyed()) return;
        Ui u=new Ui(host);
        ScrollView scroll=new ScrollView(host);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout list=u.box(false);
        list.setPadding(u.dp(16),u.dp(4),u.dp(16),u.dp(12));
        scroll.addView(list,new ScrollView.LayoutParams(MATCH,WRAP));
        render(host,u,list,active);

        AlertDialog.Builder builder=new AlertDialog.Builder(host)
                .setTitle(R.string.profile_list_title)
                .setView(scroll)
                .setPositiveButton(R.string.close,null);
        if (openBluetoothSettings!=null) builder.setNeutralButton(
                R.string.profile_list_bt_settings,(d,w)->{
                    if (!host.isFinishing() && !host.isDestroyed()) openBluetoothSettings.run();
                });
        AlertDialog dialog=builder.create();

        // The list is a snapshot of the profile data. Close it when the audio route
        // changes, rather than keep claiming the previous device is active or load
        // a new, possibly temporary profile independently of MainActivity.
        Handler handler=new Handler(Looper.getMainLooper());
        Runnable monitor=new Runnable() {
            @Override public void run() {
                if (!dialog.isShowing() || host.isFinishing() || host.isDestroyed()) return;
                Output now=Output.read(host);
                boolean changed=active==null ? now!=null && now.headphones :
                        now==null || !active.same(now);
                if (changed) dialog.dismiss();
                else handler.postDelayed(this,1400);
            }
        };
        Application application=host.getApplication();
        Application.ActivityLifecycleCallbacks lifecycle=new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle state) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityResumed(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) { if (a==host) dialog.dismiss(); }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
            @Override public void onActivityDestroyed(Activity a) { if (a==host) dialog.dismiss(); }
        };
        dialog.setOnDismissListener(d->{
            handler.removeCallbacks(monitor);
            application.unregisterActivityLifecycleCallbacks(lifecycle);
        });
        dialog.show();
        application.registerActivityLifecycleCallbacks(lifecycle);
        handler.postDelayed(monitor,1400);
    }

    private static void render(Context c, Ui u, LinearLayout list, Output active) {
        u.put(list,u.text(c.getString(R.string.profile_list_intro),13,MUTED,false),MATCH,WRAP,0,0);
        Set<String> shown=new HashSet<>();
        List<Entry> entries=new ArrayList<>();
        boolean hasActive=active!=null && active.headphones;
        if (hasActive) {
            entries.add(new Entry(c,active.key,active.displayName(c),active.bluetooth,active.wired,true,
                    active.temporary,active.stableIdentity,active.load(c)));
            if (active.key!=null && !active.temporary) shown.add(active.key);
        } else {
            u.put(list,u.text(c.getString(R.string.profile_list_no_active),14,BLUE,true),
                    MATCH,WRAP,0,13);
        }

        List<Output.StoredProfile> saved=Output.savedProfiles(c);
        if (saved!=null) for (Output.StoredProfile item:saved) {
            // Only persistent headphone profiles belong in history. Unknown or
            // ambiguous devices may have a current session but not a stored entry.
            if (item==null || item.key==null || item.key.startsWith("temporary:") ||
                    (!item.bluetooth && !item.wired) || !shown.add(item.key)) continue;
            entries.add(new Entry(c,item.key,item.name,item.bluetooth,item.wired,false,false,
                    item.stableIdentity,item.profile));
        }
        if (entries.isEmpty()) {
            u.put(list,u.text(c.getString(R.string.profile_list_empty),15,TEXT,false),
                    MATCH,WRAP,0,14);
        }
        // Number duplicate friendly names by their internal-key order, not active
        // status or route address. A switch of active route won't swap the numbers.
        Map<String,List<Entry>> names=new HashMap<>();
        for (Entry entry:entries) {
            String group=entry.type+"\u0000"+entry.name;
            List<Entry> same=names.get(group);
            if (same==null) { same=new ArrayList<>(); names.put(group,same); }
            same.add(entry);
        }
        for (List<Entry> same:names.values()) if (same.size()>1) {
            same.sort(Comparator.comparing(e->e.key==null?"":e.key));
            for (int i=0;i<same.size();i++) {
                Entry item=same.get(i);
                item.name=c.getString(R.string.profile_list_duplicate,item.name,i+1);
            }
        }
        for (Entry entry:entries) addCard(c,u,list,entry);
    }

    private static final class Entry {
        final String key,type;
        String name;
        final boolean current,temporary,stable;
        final Profile profile;
        Entry(Context c,String key,String title,boolean bt,boolean wired,boolean current,
              boolean temporary,boolean stable,Profile profile) {
            this.key=key; this.current=current; this.temporary=temporary;
            this.stable=stable; this.profile=profile;
            type=c.getString(bt ? R.string.profile_list_bt :
                    wired ? R.string.profile_list_wired : R.string.profile_list_headphones);
            String label=title==null ? "" : title.trim();
            // Don't expose the profile key or a MAC address as a device label.
            if (label.isEmpty() || label.matches("(?i).*(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}.*"))
                label=type;
            name=label;
        }
    }

    private static void addCard(Context c, Ui u, LinearLayout list, Entry entry) {
        LinearLayout card=u.card(list,12);
        String name=entry.name, type=entry.type;
        boolean current=entry.current, temporary=entry.temporary, stable=entry.stable;
        Profile p=entry.profile;
        TextView heading=u.put(card,u.text(name,17,TEXT,true),MATCH,WRAP,0,0);
        heading.setAccessibilityHeading(true);
        String status=c.getString(current ? R.string.profile_list_active : R.string.profile_list_inactive);
        u.put(card,u.text(c.getString(R.string.profile_list_status,type,status),13,
                current ? GREEN : MUTED,true),MATCH,WRAP,0,5);

        if (temporary) {
            u.put(card,u.text(c.getString(R.string.profile_list_temporary),12,GOLD,false),
                    MATCH,WRAP,0,4);
        } else if (!stable) {
            u.put(card,u.text(c.getString(R.string.profile_list_unverified_identity),12,MUTED,false),
                    MATCH,WRAP,0,4);
        }
        u.line(card,11);
        if (p==null) {
            u.put(card,u.text(c.getString(R.string.profile_list_unavailable),13,MUTED,false),
                    MATCH,WRAP,0,10);
            return;
        }
        LinearLayout channels=u.put(card,u.box(true),MATCH,WRAP,0,10);
        channels.setGravity(Gravity.TOP);
        channel(c,u,channels,0,R.string.left,p.left,GREEN);
        channel(c,u,channels,8,R.string.right,p.right,PURPLE);
        setting(u,card,c.getString(R.string.profile_list_master),
                c.getString(R.string.profile_list_percent,p.master),TEXT);
        u.line(card,10);
        setting(u,card,c.getString(R.string.other_apps),state(c,p.external),p.external?GREEN:MUTED);
        setting(u,card,c.getString(R.string.profile_list_boost),state(c,p.boost),p.boost?GREEN:MUTED);
        boolean auto=p.boost && p.autoBoost && stable && !temporary;
        setting(u,card,c.getString(R.string.profile_list_auto_boost),
                !stable || temporary ? c.getString(R.string.profile_list_not_available) : state(c,auto),
                auto?GREEN:MUTED);
        setting(u,card,c.getString(R.string.profile_list_mode),
                c.getString(p.sessions ? R.string.individual : R.string.global),TEXT);
    }

    private static void channel(Context c, Ui u, LinearLayout row, int gap, int label,
                                int percent, int accent) {
        LinearLayout tile=u.put(row,u.box(false),0,WRAP,gap,0);
        tile.setBackground(u.shape(TILE,14));
        tile.setPadding(u.dp(11),u.dp(9),u.dp(9),u.dp(10));
        u.put(tile,u.text(c.getString(label),13,MUTED,false),MATCH,WRAP,0,0);
        // Read the stored level directly: zero is meaningful and high values
        // remain visible even if the current session is limited to unity.
        TextView value=u.put(tile,u.text(c.getString(R.string.profile_list_percent,percent),
                24,accent,true),MATCH,WRAP,0,4);
        value.setFontFeatureSettings("tnum");
        value.setContentDescription(c.getString(R.string.profile_list_level_desc,c.getString(label),percent));
    }

    private static String state(Context c, boolean on) {
        return c.getString(on ? R.string.profile_list_on : R.string.profile_list_off);
    }

    private static void setting(Ui u, LinearLayout card, String label, String value, int color) {
        LinearLayout row=u.put(card,u.box(true),MATCH,WRAP,0,9);
        row.setGravity(Gravity.TOP);
        u.put(row,u.text(label,13,MUTED,false),0,WRAP,0,0);
        TextView text=u.put(row,u.text(value,13,color,true),0,WRAP,9,0);
        text.setGravity(Gravity.END | Gravity.TOP);
    }
}
