package org.dx29.pes2017native;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.app.PendingIntent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
    private static final int REQUEST_GAME_FOLDER = 2001;
    private static final String PREFS = "pes2017_launcher";
    private static final String PREF_FOLDER = "game_folder_uri";
    private static final String TERMUX_PACKAGE = "com.termux";
    private static final String TERMUX_X11_PACKAGE = "com.termux.x11";
    private static final String TERMUX_RUN_PERMISSION = "com.termux.permission.RUN_COMMAND";
    private static final String TERMUX_RUN_SERVICE = "com.termux.app.RunCommandService";
    private static final String TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash";
    private static final String TERMUX_HOME = "/data/data/com.termux/files/home";
    private static final String TERMUX_RUN_ACTION = "com.termux.RUN_COMMAND";
    private static final String TERMUX_ASSET_SETUP = "scripts/setup-hangover-runtime.sh";
    private static final String TERMUX_ASSET_LAUNCH = "scripts/launch-pes2017.sh";
    private static final String TERMUX_X11_RELEASES =
            "https://github.com/termux/termux-x11/releases/tag/nightly";
    private static final String TERMUX_RELEASES =
            "https://github.com/termux/termux-app/releases/latest";

    static { System.loadLibrary("pesnative"); }

    private static native String nativeStatus();

    private final int bg = Color.rgb(13, 19, 28);
    private final int cardBg = Color.rgb(24, 34, 47);
    private final int accent = Color.rgb(0, 190, 245);
    private final int mainText = Color.rgb(239, 245, 250);
    private final int mutedText = Color.rgb(157, 174, 190);

    private SharedPreferences preferences;
    private Uri gameFolderUri;
    private TextView folderStatus;
    private TextView gameStatus;
    private TextView runtimeStatus;
    private Button chooseFolderButton;
    private ScanResult lastScan;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        getWindow().setStatusBarColor(Color.rgb(9, 14, 21));
        getWindow().setNavigationBarColor(Color.rgb(9, 14, 21));
        buildLauncher();
        restoreGameFolder();
    }

    @Override protected void onResume() {
        super.onResume();
        if (runtimeStatus == null) return;
        String lastResult = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(TermuxResultReceiver.PREF_LAST_RESULT, null);
        if (lastResult != null && !lastResult.trim().isEmpty()) {
            runtimeStatus.setText("Hasil perintah terakhir: " + lastResult);
        }
    }

    private void buildLauncher() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        page.setPadding(pad, dp(14), pad, dp(22));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(4), dp(4), dp(4), dp(14));

        TextView eyebrow = text("ANDROID ARM64  /  EXPERIMENTAL PORT", 11, accent, true);
        eyebrow.setLetterSpacing(0.08f);
        header.addView(eyebrow);

        TextView title = text("PES 2017", 31, mainText, true);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        header.addView(title);

        TextView subtitle = text("GAME LAUNCHER", 13, mutedText, true);
        subtitle.setLetterSpacing(0.16f);
        header.addView(subtitle);
        page.addView(header);

        LinearLayout gameCard = card();
        gameCard.addView(sectionTitle("01  /  GAME FILES"));
        folderStatus = text("Folder game belum dipilih.", 13, mutedText, false);
        folderStatus.setPadding(0, dp(7), 0, dp(9));
        gameCard.addView(folderStatus);

        chooseFolderButton = actionButton("PILIH FOLDER PES 2017", true);
        chooseFolderButton.setOnClickListener(v -> openFolderPicker());
        gameCard.addView(chooseFolderButton);

        gameStatus = text("Belum ada pemeriksaan file game.", 12, mutedText, false);
        gameStatus.setPadding(0, dp(10), 0, 0);
        gameCard.addView(gameStatus);
        page.addView(gameCard, cardParams());

        LinearLayout settingsCard = card();
        settingsCard.addView(sectionTitle("02  /  GRAPHICS SETTINGS"));
        settingsCard.addView(settingRow("Graphics profile", "graphics_profile",
                new String[]{"Performance", "Balanced", "Quality"}, 1));
        settingsCard.addView(settingRow("Render resolution", "render_resolution",
                new String[]{"Auto / device", "1280 × 720", "960 × 540", "854 × 480"}, 0));
        settingsCard.addView(settingRow("Render scale", "render_scale",
                new String[]{"100%", "90%", "80%", "75%", "66%", "50%"}, 0));
        settingsCard.addView(settingRow("FPS limit", "fps_limit",
                new String[]{"30 FPS", "45 FPS", "60 FPS", "90 FPS"}, 1));
        TextView settingsNote = text(
                "FPS limit diterapkan melalui DXVK saat runtime aktif. Render resolution dan render scale masih disimpan sebagai preferensi; belum dipaksakan ke game.",
                11, mutedText, false);
        settingsNote.setPadding(0, dp(10), 0, 0);
        settingsCard.addView(settingsNote);
        Button exportButton = actionButton("EXPORT CONFIG KE FOLDER GAME", false);
        exportButton.setOnClickListener(v -> exportLauncherConfig());
        LinearLayout.LayoutParams exportParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        exportParams.topMargin = dp(12);
        settingsCard.addView(exportButton, exportParams);
        page.addView(settingsCard, cardParams());

        LinearLayout launchCard = card();
        launchCard.addView(sectionTitle("03  /  START GAME"));
        runtimeStatus = text(
                "Runtime: Hangover-Wine + FEX i386 + DXVK D3D9. Membutuhkan Termux dan aplikasi Termux:X11.",
                13, mutedText, false);
        runtimeStatus.setPadding(0, dp(8), 0, dp(10));
        launchCard.addView(runtimeStatus);

        Button setupRuntimeButton = actionButton("INSTALL / UPDATE HANGOVER RUNTIME", false);
        setupRuntimeButton.setOnClickListener(v -> requestRuntimeSetup());
        launchCard.addView(setupRuntimeButton);

        Button getX11Button = actionButton("DOWNLOAD TERMUX:X11 APP", false);
        LinearLayout.LayoutParams x11Params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        x11Params.topMargin = dp(8);
        getX11Button.setOnClickListener(v -> openExternalUrl(TERMUX_X11_RELEASES));
        launchCard.addView(getX11Button, x11Params);

        Button launchButton = actionButton("JALANKAN PES 2017", true);
        LinearLayout.LayoutParams launchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        launchParams.topMargin = dp(8);
        launchButton.setOnClickListener(v -> requestLaunch());
        launchCard.addView(launchButton, launchParams);

        TextView runtimeHelp = text(
                "Pertama kali: izinkan RUN_COMMAND untuk launcher ini, aktifkan allow-external-apps di Termux, dan beri Termux akses penyimpanan. Installer tidak mengubah izin keamanan itu secara diam-diam.",
                11, mutedText, false);
        runtimeHelp.setPadding(0, dp(10), 0, 0);
        launchCard.addView(runtimeHelp);

        TextView buildInfo = text(nativeStatus(), 10, mutedText, false);
        buildInfo.setPadding(0, dp(12), 0, 0);
        launchCard.addView(buildInfo);
        page.addView(launchCard, cardParams());

        TextView footer = text("PES2017 ANDROID NATIVE  •  DEVELOPMENT BUILD", 10,
                mutedText, true);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(10), 0, 0);
        page.addView(footer);

        scroll.addView(page);
        setContentView(scroll);
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16), dp(15), dp(16), dp(16));
        layout.setBackground(roundRect(cardBg, dp(15), Color.rgb(39, 55, 72)));
        return layout;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(13);
        return params;
    }

    private TextView sectionTitle(String value) {
        TextView view = text(value, 12, accent, true);
        view.setLetterSpacing(0.09f);
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return view;
    }

    private Button actionButton(String label, boolean primary) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(12);
        button.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        button.setTextColor(primary ? Color.rgb(5, 18, 27) : mainText);
        button.setAllCaps(false);
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        button.setBackground(roundRect(primary ? accent : cardBg, dp(10), accent));
        return button;
    }

    private LinearLayout settingRow(String label, String key, String[] options, int defaultIndex) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(5));

        TextView name = text(label, 13, mainText, false);
        row.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        int selected = preferences.getInt(key, defaultIndex);
        if (selected < 0 || selected >= options.length) selected = defaultIndex;
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent,
                    View view, int position, long id) {
                preferences.edit().putInt(key, position).apply();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        row.addView(spinner, new LinearLayout.LayoutParams(dp(160),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return spinnerWithLabel(row);
    }

    private LinearLayout spinnerWithLabel(LinearLayout row) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(row);
        View line = new View(this);
        line.setBackgroundColor(Color.rgb(48, 65, 83));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        params.topMargin = dp(4);
        wrapper.addView(line, params);
        return wrapper;
    }

    private GradientDrawable roundRect(int color, int radius, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void openFolderPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_GAME_FOLDER);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_GAME_FOLDER || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if (flags == 0) throw new SecurityException("Folder provider tidak memberi izin akses.");
            getContentResolver().takePersistableUriPermission(uri, flags);
            gameFolderUri = uri;
            preferences.edit().putString(PREF_FOLDER, uri.toString()).apply();
            scanAndDisplayFolder();
        } catch (SecurityException exception) {
            folderStatus.setText("Akses folder ditolak: " + exception.getMessage());
        }
    }

    private void restoreGameFolder() {
        String saved = preferences.getString(PREF_FOLDER, null);
        if (saved == null) return;
        try {
            gameFolderUri = Uri.parse(saved);
            scanAndDisplayFolder();
        } catch (RuntimeException exception) {
            gameFolderUri = null;
            folderStatus.setText("Folder tersimpan tidak dapat dibuka. Pilih ulang folder game.");
        }
    }

    private void scanAndDisplayFolder() {
        if (gameFolderUri == null) return;
        chooseFolderButton.setEnabled(false);
        folderStatus.setText("Memeriksa folder game...");
        new Thread(() -> {
            ScanResult result = scanGameFolder(gameFolderUri);
            runOnUiThread(() -> {
                lastScan = result;
                chooseFolderButton.setEnabled(true);
                folderStatus.setText("Folder game terhubung.");
                gameStatus.setText(result.toDisplayText());
            });
        }, "pes-folder-scan").start();
    }

    private ScanResult scanGameFolder(Uri treeUri) {
        ScanResult result = new ScanResult();
        try {
            String rootId = DocumentsContract.getTreeDocumentId(treeUri);
            scanDirectory(treeUri, rootId, "", 0, result);
        } catch (Exception exception) {
            result.error = exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
        return result;
    }

    private boolean isPe32X86(Uri treeUri, String documentId) {
        byte[] header = readPrefix(treeUri, documentId, 64 * 1024);
        if (header == null || header.length < 64 || header[0] != 'M' || header[1] != 'Z') {
            return false;
        }
        int peOffset = ByteBuffer.wrap(header, 0x3c, 4)
                .order(ByteOrder.LITTLE_ENDIAN).getInt();
        if (peOffset < 64 || peOffset > header.length - 26) return false;
        ByteBuffer pe = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        if (pe.getInt(peOffset) != 0x00004550) return false;
        int machine = Short.toUnsignedInt(pe.getShort(peOffset + 4));
        int optionalMagic = Short.toUnsignedInt(pe.getShort(peOffset + 24));
        return machine == 0x014c && optionalMagic == 0x010b;
    }

    private boolean hasCpkSignature(Uri treeUri, String documentId) {
        byte[] header = readPrefix(treeUri, documentId, 4);
        return header != null && header.length == 4
                && header[0] == 'C' && header[1] == 'P'
                && header[2] == 'K' && header[3] == ' ';
    }

    private byte[] readPrefix(Uri treeUri, String documentId, int limit) {
        Uri documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
        try (InputStream input = getContentResolver().openInputStream(documentUri)) {
            if (input == null) return null;
            byte[] buffer = new byte[limit];
            int used = 0;
            while (used < limit) {
                int count = input.read(buffer, used, limit - used);
                if (count < 0) break;
                if (count == 0) continue;
                used += count;
            }
            byte[] result = new byte[used];
            System.arraycopy(buffer, 0, result, 0, used);
            return result;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void scanDirectory(Uri treeUri, String documentId, String prefix,
            int depth, ScanResult result) {
        if (depth > 3 || (result.exeValid && result.dt00Valid && result.dt10Valid)) return;
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId);
        String[] projection = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };

        try (Cursor cursor = getContentResolver().query(
                childrenUri, projection, null, null, null)) {
            if (cursor == null) return;
            int idIndex = cursor.getColumnIndexOrThrow(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameIndex = cursor.getColumnIndexOrThrow(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            int mimeIndex = cursor.getColumnIndexOrThrow(
                    DocumentsContract.Document.COLUMN_MIME_TYPE);

            while (cursor.moveToNext()) {
                String id = cursor.getString(idIndex);
                String name = cursor.getString(nameIndex);
                String mime = cursor.getString(mimeIndex);
                if (name == null) continue;

                String lower = name.toLowerCase(Locale.ROOT);
                String path = prefix.isEmpty() ? name : prefix + "/" + name;
                if ("pes2017.exe".equals(lower)) {
                    result.exeFound = true;
                    result.exePath = path;
                    result.exeDocumentId = id;
                    result.exeValid = isPe32X86(treeUri, id);
                } else if (lower.endsWith(".cpk")) {
                    result.cpkCount++;
                    boolean validCpk = hasCpkSignature(treeUri, id);
                    if ("dt00_win.cpk".equals(lower)) {
                        result.dt00Found = true;
                        result.dt00Valid = validCpk;
                        result.dt00DocumentId = id;
                    }
                    if ("dt10_win.cpk".equals(lower)) {
                        result.dt10Found = true;
                        result.dt10Valid = validCpk;
                        result.dt10DocumentId = id;
                    }
                    if (result.cpkNames.length() < 180) {
                        if (result.cpkNames.length() > 0) result.cpkNames.append(", ");
                        result.cpkNames.append(name);
                    }
                } else if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)
                        && depth < 3) {
                    scanDirectory(treeUri, id, path, depth + 1, result);
                }

                if (result.exeValid && result.dt00Valid && result.dt10Valid) break;
            }
        }
    }

    private void requestRuntimeSetup() {
        if (!ensureTermuxInstalled()) return;
        if (!ensureTermuxRunPermission()) return;

        new AlertDialog.Builder(this)
                .setTitle("Install runtime PES 2017")
                .setMessage("Installer akan memasang Hangover-Wine 11.16, backend FEX untuk Windows x86-32, Termux:X11 companion package, driver Vulkan Turnip, lalu mengunduh DXVK 3.1.1 x32 + AArch64 dengan verifikasi SHA-256. Paket runtime berukuran puluhan MB dan memerlukan koneksi internet.\n\nAPK Termux:X11 tetap harus dipasang terpisah dari tombol DOWNLOAD TERMUX:X11 APP. Izin Android dan allow-external-apps tidak diubah otomatis.")
                .setNegativeButton("BATAL", null)
                .setPositiveButton("INSTALL", (dialog, which) ->
                        sendTermuxScriptFromAssets(TERMUX_ASSET_SETUP,
                                new String[]{"-s"}, "Install PES2017 runtime",
                                "Install Hangover-Wine, FEX i386, Turnip, Termux:X11 package, and DXVK.",
                                "0"))
                .show();
    }

    private void requestLaunch() {
        if (gameFolderUri == null) {
            new AlertDialog.Builder(this)
                    .setTitle("Folder game belum dipilih")
                    .setMessage("Pilih folder instalasi PES 2017 terlebih dahulu.")
                    .setPositiveButton("OK", null).show();
            return;
        }

        if (lastScan == null) {
            scanAndDisplayFolder();
            new AlertDialog.Builder(this)
                    .setTitle("Scan folder sedang berjalan")
                    .setMessage("Tunggu sampai hasil pemeriksaan EXE dan CPK muncul, kemudian tekan JALANKAN PES 2017 lagi.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        if (!lastScan.exeValid || !lastScan.dt00Valid || !lastScan.dt10Valid) {
            new AlertDialog.Builder(this)
                    .setTitle("Validasi data game gagal")
                    .setMessage("Dibutuhkan PES2017.exe PE32/x86 yang valid serta dt00_win.cpk dan dt10_win.cpk dengan signature CPK yang benar. Periksa hasil scan di panel GAME FILES.")
                    .setPositiveButton("OK", null).show();
            return;
        }

        if (!ensureTermuxInstalled() || !ensureTermuxRunPermission()) return;

        String gameRoot = resolvePrimaryStorageTreePath(gameFolderUri);
        if (gameRoot == null) {
            new AlertDialog.Builder(this)
                    .setTitle("Folder game tidak didukung")
                    .setMessage("Pilih folder dari Penyimpanan internal bersama (primary), misalnya Download/PES2017. Termux tidak dapat membaca folder Google Drive, SAF cloud provider, atau volume SD card melalui path POSIX ini.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        if (!isSafeRelativePath(lastScan.exePath)) {
            showError("Path PES2017.exe tidak aman.");
            return;
        }

        Intent x11Intent = getPackageManager().getLaunchIntentForPackage(TERMUX_X11_PACKAGE);
        if (!isPackageInstalled(TERMUX_X11_PACKAGE) || x11Intent == null) {
            new AlertDialog.Builder(this)
                    .setTitle("Aplikasi Termux:X11 belum terpasang")
                    .setMessage("Pasang termux-x11-default-release.apk dari halaman resmi nightly, lalu kembali ke launcher. Installer runtime memasang paket pendamping Termux:X11, bukan APK Android-nya.")
                    .setNegativeButton("BATAL", null)
                    .setPositiveButton("BUKA HALAMAN X11", (dialog, which) ->
                            openExternalUrl(TERMUX_X11_RELEASES))
                    .show();
            return;
        }

        String fps = selectedValue("fps_limit",
                new String[]{"30", "45", "60", "90"}, 1);
        runtimeStatus.setText("Menyiapkan Termux:X11 dan mengirim perintah Hangover ke Termux...");
        boolean commandSent = sendTermuxScriptFromAssets(TERMUX_ASSET_LAUNCH,
                new String[]{"-s", "--", gameRoot, lastScan.exePath, fps},
                "Run PES 2017",
                "Run PES 2017 through Hangover-Wine (i386 FEX) and DXVK D3D9.",
                "2");
        if (!commandSent) return;
        try {
            startActivity(x11Intent);
        } catch (RuntimeException exception) {
            showError("Tidak dapat membuka Termux:X11: " + exception.getMessage());
        }
    }

    private boolean ensureTermuxInstalled() {
        if (isPackageInstalled(TERMUX_PACKAGE)) return true;
        new AlertDialog.Builder(this)
                .setTitle("Termux belum terpasang")
                .setMessage("Pasang Termux dari sumber resmi (GitHub atau F-Droid), buka sekali, lalu ulangi. RUN_COMMAND membutuhkan Termux versi 0.109 atau lebih baru karena launcher mengirim skrip melalui stdin.")
                .setNegativeButton("BATAL", null)
                .setPositiveButton("BUKA HALAMAN TERMUX", (dialog, which) ->
                        openExternalUrl(TERMUX_RELEASES))
                .show();
        return false;
    }

    private boolean ensureTermuxRunPermission() {
        if (checkSelfPermission(TERMUX_RUN_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        new AlertDialog.Builder(this)
                .setTitle("Izin RUN_COMMAND diperlukan")
                .setMessage("Android mewajibkan izin khusus agar launcher boleh mengirim perintah ke Termux. Buka App Info launcher ini → Permissions → Additional permissions → Run commands in Termux environment.\n\nDi Termux, edit ~/.termux/termux.properties dan tambahkan allow-external-apps=true, lalu restart Termux. Beri Termux izin Files and media / All files access dan jalankan termux-setup-storage.")
                .setNegativeButton("NANTI", null)
                .setPositiveButton("BUKA APP INFO", (dialog, which) -> openOwnAppSettings())
                .show();
        return false;
    }

    private boolean isPackageInstalled(String packageName) {
        try {
            getPackageManager().getApplicationInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException exception) {
            return false;
        }
    }

    private void openOwnAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        try {
            startActivity(intent);
        } catch (RuntimeException exception) {
            showError("Tidak dapat membuka App Info: " + exception.getMessage());
        }
    }

    private void openExternalUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException exception) {
            showError("Tidak dapat membuka tautan: " + exception.getMessage());
        }
    }

    private void showError(String message) {
        new AlertDialog.Builder(this)
                .setTitle("PES 2017 Launcher")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private String resolvePrimaryStorageTreePath(Uri treeUri) {
        try {
            String documentId = DocumentsContract.getTreeDocumentId(treeUri);
            int separator = documentId.indexOf(':');
            if (separator <= 0 || !"primary".equalsIgnoreCase(
                    documentId.substring(0, separator))) return null;
            String relative = documentId.substring(separator + 1);
            for (String part : relative.split("/")) {
                if ("..".equals(part) || ".".equals(part)) return null;
            }
            File root = new File("/storage/emulated/0");
            return relative.isEmpty() ? root.getAbsolutePath()
                    : new File(root, relative).getAbsolutePath();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private boolean isSafeRelativePath(String path) {
        if (path == null || path.isEmpty() || path.startsWith("/")
                || path.indexOf('\\') >= 0) return false;
        for (String part : path.split("/")) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return false;
        }
        return true;
    }

    private String readAssetScript(String assetPath) throws IOException {
        try (InputStream input = getAssets().open(assetPath);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private boolean sendTermuxScriptFromAssets(String assetPath, String[] arguments,
            String label, String description, String sessionAction) {
        try {
            String script = readAssetScript(assetPath);
            Intent intent = new Intent();
            intent.setClassName(TERMUX_PACKAGE, TERMUX_RUN_SERVICE);
            intent.setAction(TERMUX_RUN_ACTION);
            intent.putExtra("com.termux.RUN_COMMAND_PATH", TERMUX_BASH);
            intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arguments);
            intent.putExtra("com.termux.RUN_COMMAND_STDIN", script);
            intent.putExtra("com.termux.RUN_COMMAND_WORKDIR", TERMUX_HOME);
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);
            intent.putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", sessionAction);
            intent.putExtra("com.termux.RUN_COMMAND_COMMAND_LABEL", label);
            intent.putExtra("com.termux.RUN_COMMAND_COMMAND_DESCRIPTION", description);

            int requestCode = (int) (System.nanoTime() & 0x7fffffff);
            Intent resultIntent = new Intent(this, TermuxResultReceiver.class);
            resultIntent.putExtra("pes_launcher_label", label);
            int pendingFlags = PendingIntent.FLAG_ONE_SHOT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pendingFlags |= PendingIntent.FLAG_MUTABLE;
            }
            PendingIntent resultPendingIntent = PendingIntent.getBroadcast(
                    this, requestCode, resultIntent, pendingFlags);
            intent.putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", resultPendingIntent);

            startService(intent);
            runtimeStatus.setText("Perintah dikirim ke Termux. Pantau sesi Termux sampai script selesai; status ini belum berarti runtime berhasil.");
            Toast.makeText(this, "Perintah dikirim ke Termux.", Toast.LENGTH_LONG).show();
            return true;
        } catch (SecurityException exception) {
            showError("Termux menolak RUN_COMMAND. Periksa izin khusus launcher dan allow-external-apps=true di Termux.\n\n" + exception.getMessage());
            return false;
        } catch (Exception exception) {
            showError("Gagal mengirim perintah ke Termux: "
                    + exception.getClass().getSimpleName() + ": " + exception.getMessage());
            return false;
        }
    }

    private void exportLauncherConfig() {
        if (gameFolderUri == null) {
            Toast.makeText(this, "Pilih folder game terlebih dahulu.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            StringBuilder ini = new StringBuilder();
            ini.append("# Generated by PES2017 Android Launcher\n");
            ini.append("# Hangover-Wine + FEX i386 + DXVK D3D9 to Vulkan runtime.\n");
            ini.append("# FPS cap is written to dxvk.conf by the launch script.\n");
            ini.append("# Resolution, render scale and graphics profile are saved preferences only.\n");
            ini.append("game_exe=PES2017.exe\n");
            ini.append("game_arch=x86\n");
            ini.append("renderer=dxvk-d3d9-vulkan\n");
            ini.append("runtime=hangover-fex-i386\n");
            ini.append("graphics_profile=").append(selectedValue("graphics_profile",
                    new String[]{"performance", "balanced", "quality"}, 1)).append('\n');
            ini.append("render_resolution=").append(selectedValue("render_resolution",
                    new String[]{"auto", "1280x720", "960x540", "854x480"}, 0)).append('\n');
            ini.append("render_scale=").append(selectedValue("render_scale",
                    new String[]{"100", "90", "80", "75", "66", "50"}, 0)).append('\n');
            ini.append("fps_limit=").append(selectedValue("fps_limit",
                    new String[]{"30", "45", "60", "90"}, 1)).append('\n');

            String rootId = DocumentsContract.getTreeDocumentId(gameFolderUri);
            Uri rootUri = DocumentsContract.buildDocumentUriUsingTree(gameFolderUri, rootId);
            Uri configUri = findChildDocument(gameFolderUri, rootId, "pes2017_launcher.ini");
            if (configUri == null) {
                configUri = DocumentsContract.createDocument(getContentResolver(), rootUri,
                        "text/plain", "pes2017_launcher.ini");
            }
            if (configUri == null) throw new IOException("Tidak dapat membuat file konfigurasi.");
            try (OutputStream output = getContentResolver().openOutputStream(configUri, "wt")) {
                if (output == null) throw new IOException("Folder tidak mengizinkan penulisan.");
                output.write(ini.toString().getBytes(StandardCharsets.UTF_8));
                output.flush();
            }
            Toast.makeText(this, "pes2017_launcher.ini berhasil diekspor.", Toast.LENGTH_LONG).show();
        } catch (Exception exception) {
            new AlertDialog.Builder(this)
                    .setTitle("Ekspor konfigurasi gagal")
                    .setMessage(exception.getClass().getSimpleName() + ": " + exception.getMessage()
                            + "\n\nPastikan folder game memberi izin baca dan tulis.")
                    .setPositiveButton("OK", null).show();
        }
    }

    private String selectedValue(String key, String[] values, int defaultIndex) {
        int index = preferences.getInt(key, defaultIndex);
        if (index < 0 || index >= values.length) index = defaultIndex;
        return values[index];
    }

    private Uri findChildDocument(Uri treeUri, String parentId, String wantedName) {
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
        String[] projection = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
        };
        try (Cursor cursor = getContentResolver().query(childrenUri, projection, null, null, null)) {
            if (cursor == null) return null;
            int idIndex = cursor.getColumnIndexOrThrow(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameIndex = cursor.getColumnIndexOrThrow(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            while (cursor.moveToNext()) {
                if (wantedName.equalsIgnoreCase(cursor.getString(nameIndex))) {
                    return DocumentsContract.buildDocumentUriUsingTree(
                            treeUri, cursor.getString(idIndex));
                }
            }
        }
        return null;
    }

    private static final class ScanResult {
        boolean exeFound;
        boolean exeValid;
        boolean dt00Found;
        boolean dt10Found;
        boolean dt00Valid;
        boolean dt10Valid;
        String exeDocumentId = "";
        String dt00DocumentId = "";
        String dt10DocumentId = "";
        int cpkCount;
        String exePath = "";
        String error;
        final StringBuilder cpkNames = new StringBuilder();

        String toDisplayText() {
            if (error != null) return "Gagal membaca folder: " + error;
            StringBuilder text = new StringBuilder();
            text.append(exeFound ? (exeValid ? "✓ PES2017.exe PE32/x86 valid" :
                    "⚠ PES2017.exe ditemukan, tetapi header PE32/x86 tidak valid") :
                    "✕ PES2017.exe belum ditemukan");
            if (exeFound) text.append("\n  ").append(exePath);
            text.append("\n").append(cpkCount).append(" file CPK ditemukan");
            if (cpkNames.length() > 0) text.append(": ").append(cpkNames);
            text.append("\n").append(dt00Found ? (dt00Valid ? "✓ dt00_win.cpk valid" :
                    "⚠ dt00_win.cpk signature salah") : "○ dt00_win.cpk belum terdeteksi");
            text.append("\n").append(dt10Found ? (dt10Valid ? "✓ dt10_win.cpk valid" :
                    "⚠ dt10_win.cpk signature salah") : "○ dt10_win.cpk belum terdeteksi");
            return text.toString();
        }
    }
}
