package org.dx29.pes2017native;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

public final class TermuxResultReceiver extends BroadcastReceiver {
    private static final String RESULT_BUNDLE = "result";
    private static final String RESULT_STDOUT = "stdout";
    private static final String RESULT_EXIT_CODE = "exitCode";
    private static final String RESULT_ERR = "err";
    private static final String RESULT_ERRMSG = "errmsg";

    static final String PREFS = "pes2017_launcher";
    static final String PREF_LAST_RESULT = "runtime_last_result";
    static final String PREF_LAST_RESULT_TIME = "runtime_last_result_time";

    @Override public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        Bundle result = intent.getBundleExtra(RESULT_BUNDLE);
        if (result == null) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(PREF_LAST_RESULT, "Termux tidak mengembalikan result bundle.")
                    .putLong(PREF_LAST_RESULT_TIME, System.currentTimeMillis())
                    .apply();
            return;
        }

        int exitCode = result.getInt(RESULT_EXIT_CODE, Integer.MIN_VALUE);
        int errorCode = result.getInt(RESULT_ERR, 0);
        String label = intent.getStringExtra("pes_launcher_label");
        if (label == null || label.trim().isEmpty()) label = "Termux command";

        String errorMessage = result.getString(RESULT_ERRMSG, "");
        String stdout = result.getString(RESULT_STDOUT, "");
        StringBuilder status = new StringBuilder(label);
        status.append(": ");
        if (errorCode != -1) {
            status.append("Termux service error ").append(errorCode);
            if (!errorMessage.isEmpty()) status.append(" — ").append(errorMessage);
        } else if (exitCode == 0) {
            status.append("selesai (exit 0).");
        } else {
            status.append("gagal (exit ").append(exitCode).append(").");
        }

        if (!stdout.trim().isEmpty() && (errorCode != -1 || exitCode != 0)) {
            String excerpt = stdout.trim();
            if (excerpt.length() > 1800) excerpt = excerpt.substring(excerpt.length() - 1800);
            status.append("\n").append(excerpt);
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_LAST_RESULT, status.toString())
                .putLong(PREF_LAST_RESULT_TIME, System.currentTimeMillis())
                .apply();
    }
}
