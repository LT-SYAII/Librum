package app.librum.reader;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/** A one-line home screen card for the book in progress. */
public final class ContinueWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, views(context));
    }

    public static RemoteViews views(Context context) {
        RemoteViews views =
                new RemoteViews(context.getPackageName(), R.layout.widget_continue);
        boolean locked = context.getSharedPreferences("library", 0).getBoolean("locked", false);
        List<Book> visible = Library.get(context).books();
        visible.removeIf(b -> b.hidden || b.removed != 0);
        Book book = locked ? null : current(visible);
        if (book == null) {
            views.setTextViewText(R.id.widget_title, locked ? "Librum" : "Your library is empty");
            views.setTextViewText(R.id.widget_status, locked ? "Unlock to read" : "Import a book in Librum");
            views.setViewVisibility(R.id.widget_progress, View.GONE);
        } else {
            views.setTextViewText(R.id.widget_title, book.title);
            views.setTextViewText(R.id.widget_status, book.statusLabel());
            views.setProgressBar(R.id.widget_progress, 100, book.percent, false);
        }
        Intent open =
                new Intent(context, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                        context,
                        0,
                        open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return views;
    }

    private static Book current(List<Book> books) {
        Book reading = null;
        for (Book book : books) {
            if (book.status == Book.READING && (reading == null || book.opened > reading.opened))
                reading = book;
        }
        if (reading != null) return reading;
        for (Book book : books) if (book.status == Book.UNREAD) return book;
        return books.isEmpty() ? null : books.get(0);
    }

    /** Repaints every placed widget after the library changes. */
    public static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ContinueWidget.class));
        if (ids == null) return;
        for (int id : ids) manager.updateAppWidget(id, views(context));
    }
}
