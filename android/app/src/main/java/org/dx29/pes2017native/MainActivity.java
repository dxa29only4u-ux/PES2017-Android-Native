package org.dx29.pes2017native;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int REQUEST_OPEN_PE = 1001;
    private static final int MAX_PE_SIZE = 256 * 1024 * 1024;

    static { System.loadLibrary("pesnative"); }

    private static native String nativeStatus();
    private static native String nativeInspectPe(byte[] data);

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Button inspectButton;
    private TextView resultView;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, padding);

        TextView status = new TextView(this);
        status.setText(nativeStatus()
                + "\n\nThis app inspects PE metadata only. It does not run Windows games.");
        status.setTextSize(15);
        layout.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        inspectButton = new Button(this);
        inspectButton.setText("Select PES2017.exe / PE file");
        inspectButton.setOnClickListener(view -> openPePicker());
        layout.addView(inspectButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        resultView = new TextView(this);
        resultView.setText("No PE file selected.");
        resultView.setTextSize(13);
        resultView.setTextIsSelectable(true);
        resultView.setTypeface(android.graphics.Typeface.MONOSPACE);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(resultView);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        scrollParams.topMargin = padding;
        layout.addView(scroll, scrollParams);

        setContentView(layout);
    }

    private void openPePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQUEST_OPEN_PE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_OPEN_PE || resultCode != RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }

        Uri uri = data.getData();
        inspectButton.setEnabled(false);
        resultView.setText("Reading and inspecting PE file...");

        executor.execute(() -> {
            try (InputStream input = getContentResolver().openInputStream(uri);
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                if (input == null) {
                    throw new IOException("Unable to open selected document.");
                }
                byte[] buffer = new byte[64 * 1024];
                int total = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    total += count;
                    if (total > MAX_PE_SIZE) {
                        throw new IOException("File exceeds the 256 MiB inspection limit.");
                    }
                    output.write(buffer, 0, count);
                }

                String report = nativeInspectPe(output.toByteArray());
                runOnUiThread(() -> resultView.setText(report));
            } catch (IOException exception) {
                runOnUiThread(() -> resultView.setText(
                        "Unable to inspect file: " + exception.getMessage()));
            } finally {
                runOnUiThread(() -> inspectButton.setEnabled(true));
            }
        });
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
