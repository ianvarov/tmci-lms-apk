package uz.tmci.lms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class ClassReminderReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "tmci_class_reminders";
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_TIME = "extra_time";
    public static final String EXTRA_ID = "extra_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra(EXTRA_TITLE);
        String time = intent.getStringExtra(EXTRA_TIME);
        int id = intent.getIntExtra(EXTRA_ID, 100);
        if (title == null || title.isEmpty()) title = "Dars boshlanadi";
        if (time == null) time = "";

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Dars eslatmalari",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Dars boshlanishidan 15 daqiqa oldin eslatma");
            nm.createNotificationChannel(channel);
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                context,
                id,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);

        Notification notification = builder
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("15 daqiqadan keyin dars")
                .setContentText(time.isEmpty() ? title : (time + " · " + title))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();

        try {
            nm.notify(id, notification);
        } catch (SecurityException ignored) {
        }
    }
}