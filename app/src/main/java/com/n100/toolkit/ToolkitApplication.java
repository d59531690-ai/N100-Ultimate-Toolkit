package com.n100.toolkit;

import android.app.Application;
import android.os.Build;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ToolkitApplication extends Application {
    private static final String TAG = "N100Toolkit";
    private Thread.UncaughtExceptionHandler previous;

    @Override public void onCreate() {
        super.onCreate();
        previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                File log = new File(getFilesDir(), "toolkit_error_log.txt");
                StringWriter sw = new StringWriter();
                throwable.printStackTrace(new PrintWriter(sw));
                String record = "\n===== CRASH " +
                    new SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(new Date()) +
                    " =====\nThread: " + thread.getName() +
                    "\nDevice: " + Build.MANUFACTURER + " " + Build.MODEL +
                    "\nAndroid: " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")" +
                    "\nApp version: 7.0 (versionCode 7)\n" + sw + "\n";
                try (FileOutputStream out = new FileOutputStream(log, true)) {
                    out.write(record.getBytes("UTF-8"));
                    out.flush();
                }
                Log.e(TAG, "Uncaught crash recorded to app-private log", throwable);
            } catch (Throwable loggingFailure) {
                Log.e(TAG, "Could not write crash log", loggingFailure);
            }
            if (previous != null) previous.uncaughtException(thread, throwable);
        });
    }
}
