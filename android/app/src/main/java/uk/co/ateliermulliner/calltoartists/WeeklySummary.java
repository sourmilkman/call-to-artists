package uk.co.ateliermulliner.calltoartists;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Sunday summary notification of every selected call's upcoming dates,
 * built on the phone at the moment it fires so the day counts are always current.
 * Also re-arms itself after a reboot or an app update.
 */
public class WeeklySummary extends BroadcastReceiver {

    static final String PREFS = "cta_weekly";
    static final String KEY_ITEMS = "items";
    static final String KEY_ENABLED = "enabled";
    static final String KEY_HOUR = "hour";
    static final String KEY_MINUTE = "minute";
    static final String ACTION_FIRE = "uk.co.ateliermulliner.calltoartists.WEEKLY_SUMMARY";
    static final String CHANNEL = "cta_weekly_summary";
    static final String EXTRA_OPEN = "cta_open";
    static final int NOTIFICATION_ID = 4301;

    // ---------- scheduling ----------

    static void saveItems(Context ctx, String json) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ITEMS, json).apply();
    }

    static void configure(Context ctx, boolean enabled, int hour, int minute) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled).putInt(KEY_HOUR, hour).putInt(KEY_MINUTE, minute).apply();
        arm(ctx);
    }

    /** Sets (or cancels) the alarm for the next Sunday at the chosen time. */
    static void arm(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = firePendingIntent(ctx);
        am.cancel(pi);
        if (!p.getBoolean(KEY_ENABLED, true)) return;

        int hour = p.getInt(KEY_HOUR, 9), minute = p.getInt(KEY_MINUTE, 0);
        ZoneId zone = ZoneId.systemDefault();
        LocalDateTime now = LocalDateTime.now(zone);
        LocalDateTime next = now.toLocalDate()
            .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            .atTime(hour, minute);
        if (!next.isAfter(now)) next = next.plusWeeks(1);
        long at = next.atZone(zone).toInstant().toEpochMilli();

        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static PendingIntent firePendingIntent(Context ctx) {
        Intent i = new Intent(ctx, WeeklySummary.class).setAction(ACTION_FIRE);
        return PendingIntent.getBroadcast(ctx, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent != null ? intent.getAction() : null;
        if (ACTION_FIRE.equals(a)) {
            notifyNow(ctx);
        }
        // Fired, rebooted or updated: always line up next Sunday.
        arm(ctx);
    }

    // ---------- content ----------

    private static final class Row {
        final long days; final boolean ongoing; final long endDays; final String line; final boolean deadline;
        Row(long days, boolean ongoing, long endDays, String line, boolean deadline) {
            this.days = days; this.ongoing = ongoing; this.endDays = endDays; this.line = line; this.deadline = deadline;
        }
    }

    private static String clip(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n - 1).trim() + "…";
    }

    private static String dayWord(long d) {
        if (d == 0) return "today";
        if (d == 1) return "tomorrow";
        return d + " days";
    }

    /** Builds the notification now from the saved list. Returns false when there was nothing to send. */
    static boolean notifyNow(Context ctx) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        String json = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "[]");
        LocalDate today = LocalDate.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK);

        List<Row> rows = new ArrayList<>();
        int watching = 0;
        try {
            JSONArray arr = new JSONArray(json);
            for (int k = 0; k < arr.length(); k++) {
                JSONObject o = arr.getJSONObject(k);
                if (o.optBoolean("watch")) { watching++; continue; }
                LocalDate d = LocalDate.parse(o.optString("date"));
                String endS = o.optString("end", "");
                LocalDate end = endS.isEmpty() ? d : LocalDate.parse(endS);
                if (end.isBefore(today)) continue;
                long days = ChronoUnit.DAYS.between(today, d);
                long endDays = ChronoUnit.DAYS.between(today, end);
                boolean ongoing = days < 0;
                String type = o.optString("type");
                String what = clip(o.optString("title"), 38) + " — " + o.optString("label");
                String time = o.optString("time", "");
                String when = ongoing
                    ? "on now, ends " + end.format(fmt) + " (" + dayWord(endDays) + ")"
                    : d.format(fmt) + (time.isEmpty() ? "" : " " + time) + " (" + dayWord(days) + ")";
                rows.add(new Row(ongoing ? 0 : days, ongoing, endDays, "• " + what + ": " + when,
                    "deadline".equals(type)));
            }
        } catch (Exception ignored) { }

        if (rows.isEmpty() && watching == 0) return false;
        Collections.sort(rows, (x, y) -> Long.compare(x.days, y.days));

        StringBuilder week = new StringBuilder(), later = new StringBuilder();
        int deadlinesThisWeek = 0, total = rows.size();
        Row nextDeadline = null;
        for (Row r : rows) {
            boolean thisWeek = r.ongoing || r.days <= 6;
            (thisWeek ? week : later).append(r.line).append('\n');
            if (r.deadline && thisWeek) deadlinesThisWeek++;
            if (r.deadline && nextDeadline == null) nextDeadline = r;
        }

        StringBuilder big = new StringBuilder();
        if (week.length() > 0) big.append("THIS WEEK\n").append(week);
        if (later.length() > 0) big.append(week.length() > 0 ? "\n" : "").append("COMING UP\n").append(later);
        if (watching > 0) big.append("\n").append(watching).append(watching == 1 ? " call" : " calls").append(" on your watch-list awaiting dates");

        String title = deadlinesThisWeek > 0
            ? "This week: " + deadlinesThisWeek + (deadlinesThisWeek == 1 ? " deadline" : " deadlines")
            : "Your week ahead: " + total + (total == 1 ? " upcoming date" : " upcoming dates");
        String collapsed = nextDeadline != null
            ? "Next deadline in " + dayWord(nextDeadline.days) + " · tap for all " + total
            : total + " upcoming dates · tap for details";

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Weekly summary", NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent open = new Intent(ctx, MainActivity.class)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN, "summary");
        PendingIntent pi = PendingIntent.getActivity(ctx, 3, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cta)
            .setColor(0xFFC9A45C)
            .setContentTitle(title)
            .setContentText(collapsed)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(big.toString().trim()))
            .setContentIntent(pi)
            .setAutoCancel(true);
        try {
            NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, b.build());
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }
}
