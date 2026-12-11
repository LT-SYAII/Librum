package app.librum.reader;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One import queue per process. A rotated activity can attach to an ongoing import. */
final class ImportJob {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    static boolean busy;
    static String result;
    static Runnable listener;
    private static boolean cleaned;

    static void start(Context context, List<Uri> files) {
        if (busy || files.isEmpty()) return;
        busy = true;
        Context app = context.getApplicationContext();
        if (listener != null) listener.run();
        IO.execute(
                () -> {
                    StringBuilder report = new StringBuilder();
                    if (!cleaned) {
                        File[] stale =
                                Library.get(app)
                                        .directory("")
                                        .listFiles((dir, name) -> name.startsWith(".import-"));
                        if (stale != null) for (File f : stale) BookFiles.discard(f);
                        cleaned = true;
                    }
                    for (Uri uri : files) {
                        if (report.length() > 0) report.append("\n");
                        try {
                            report.append(BookFiles.importUri(app, uri));
                        } catch (IOException | RuntimeException e) {
                            String why = e.getMessage();
                            report.append("Could not import book: ")
                                    .append(why == null ? "Cannot read this file." : why);
                        }
                    }
                    MAIN.post(
                            () -> {
                                busy = false;
                                result = report.toString();
                                if (listener != null) listener.run();
                            });
                });
    }
}
