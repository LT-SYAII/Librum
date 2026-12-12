package app.librum.reader;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Map;

/** One daily alarm that nudges the reader while the day's reading goal is still open. */
public final class ReadingReminder extends BroadcastReceiver {
    private static final String ACTION = "app.librum.reader.REMIND";
    private static final String CHANNEL = "reading";

    public static void schedule(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        Calendar at = Calendar.getInstance();
        at.set(Calendar.HOUR_OF_DAY, 20);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        if (at.getTimeInMillis() <= System.currentTimeMillis()) at.add(Calendar.DAY_OF_YEAR, 1);
        alarms.setInexactRepeating(
                AlarmManager.RTC_WAKEUP, at.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pending(context));
    }

    public static void cancel(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) alarms.cancel(pending(context));
    }

    private static PendingIntent pending(Context context) {
        Intent intent = new Intent(context, ReadingReminder.class).setAction(ACTION);
        return PendingIntent.getBroadcast(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            if (context.getSharedPreferences("library", Context.MODE_PRIVATE)
                    .getBoolean("reminder", false)) schedule(context);
            return;
        }
        int goal =
                context.getSharedPreferences("library", Context.MODE_PRIVATE)
                        .getInt("goalMinutes", 0);
        if (goal <= 0) return;
        Map<String, Long> days = Library.get(context).dailyTotals();
        long read = days.getOrDefault(LocalDate.now().toString(), 0L);
        if (read >= goal * 60_000L) return;
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) return;
        manager.createNotificationChannel(
                new NotificationChannel(CHANNEL, "Reading reminders", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open =
                PendingIntent.getActivity(
                        context,
                        0,
                        new Intent(context, MainActivity.class),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification =
                new Notification.Builder(context, CHANNEL)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle("Time for a few pages?")
                        .setContentText(
                                "You still have "
                                        + Math.max(1, goal - read / 60_000L)
                                        + " min of today's reading goal open.")
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build();
        manager.notify(1, notification);
    }
}
