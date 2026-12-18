package com.winlator;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.core.FileUtils;
import com.winlator.xenvironment.RootFS;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

public class PES2017Fragment extends Fragment {
    private static final int REQUEST_GAME_FOLDER = 0x2917;
    private static final String PREFS = "pes2017_standalone";
    private static final String KEY_GAME_DIR = "game_dir";
    private static final String KEY_TREE_URI = "tree_uri";
    private static final String KEY_CONTAINER_ID = "container_id";

    private TextView folderText;
    private TextView statusText;
    private Button launchButton;
    private SharedPreferences preferences;

    @Nullable
    @Override
    public View onCreateView(@NonNull android.view.LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        preferences = requireContext().getSharedPreferences(PREFS, Activity.MODE_PRIVATE);

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(28));
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(requireContext());
        title.setText("PES 2017 Android");
        title.setTextSize(25);
        title.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(title, matchWrap());

        TextView subtitle = new TextView(requireContext());
        subtitle.setText("Standalone runtime • Android ARM64");
        subtitle.setTextSize(14);
        addSpaced(root, subtitle, 4);

        TextView engineInfo = new TextView(requireContext());
        engineInfo.setText("Wine + Box64 + DXVK + Android X server are managed inside this app. Termux and Termux:X11 are not used. Game files remain in your selected folder.");
        engineInfo.setTextSize(14);
        addSpaced(root, engineInfo, 20);

        Button selectButton = new Button(requireContext());
        selectButton.setText("Pilih folder game PES 2017");
        addSpaced(root, selectButton, 8);
        selectButton.setOnClickListener(v -> selectGameFolder());

        folderText = new TextView(requireContext());
        folderText.setTextSize(13);
        addSpaced(root, folderText, 8);

        launchButton = new Button(requireContext());
        launchButton.setText("Jalankan PES 2017");
        addSpaced(root, launchButton, 16);
        launchButton.setOnClickListener(v -> launchGame());

        Button toolsButton = new Button(requireContext());
        toolsButton.setText("Pengaturan runtime lanjutan");
        addSpaced(root, toolsButton, 8);
        toolsButton.setOnClickListener(v ->
                ((MainActivity) requireActivity()).showFragment(new ContainersFragment()));

        statusText = new TextView(requireContext());
        statusText.setTextSize(13);
        addSpaced(root, statusText, 18);

        Button refreshButton = new Button(requireContext());
        refreshButton.setText("Periksa status runtime");
        addSpaced(root, refreshButton, 6);
        refreshButton.setOnClickListener(v -> refreshStatus());

        TextView warning = new TextView(requireContext());
        warning.setText("Catatan: PES2017.exe adalah program Windows x86 32-bit. Runtime internal ini dibangun dari basis Winlator ARM64. Kompatibilitas backend WOW64 32-bit dan boot PES 2017 masih harus dibuktikan di perangkat target.");
        warning.setTextSize(12);
        addSpaced(root, warning, 18);

        refreshStatus();
        return scroll;
    }

    private void selectGameFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_GAME_FOLDER);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_GAME_FOLDER || resultCode != Activity.RESULT_OK
                || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            requireContext().getContentResolver().takePersistableUriPermission(uri,
                    data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
            String path = pathFromTreeUri(uri);
            if (path == null) {
                setStatus("Folder tidak dapat dipetakan ke path penyimpanan Android biasa. Pilih folder di penyimpanan internal.");
                return;
            }

            preferences.edit().putString(KEY_GAME_DIR, path)
                    .putString(KEY_TREE_URI, uri.toString()).apply();
            refreshStatus();
        }
        catch (Exception e) {
            setStatus("Gagal mengakses folder: " + e.getMessage());
        }
    }

    @Nullable
    private String pathFromTreeUri(Uri uri) {
        String documentId = DocumentsContract.getTreeDocumentId(uri);
        int separator = documentId.indexOf(':');
        if (separator <= 0) return null;

        String volume = documentId.substring(0, separator);
        String relative = documentId.substring(separator + 1);
        File base;
        if ("primary".equalsIgnoreCase(volume)) {
            base = Environment.getExternalStorageDirectory();
        }
        else {
            base = new File("/storage", volume);
        }

        try {
            File result = new File(base, relative).getCanonicalFile();
            String basePath = base.getCanonicalPath();
            String resultPath = result.getCanonicalPath();
            if (!resultPath.equals(basePath)
                    && !resultPath.startsWith(basePath + File.separator)) return null;
            return resultPath;
        }
        catch (IOException e) {
            return null;
        }
    }

    private void refreshStatus() {
        if (folderText == null || statusText == null) return;

        String gameDir = preferences.getString(KEY_GAME_DIR, "");
        folderText.setText(gameDir.isEmpty() ? "Folder game: belum dipilih" : "Folder game: " + gameDir);

        String validation = validateGameFolder(new File(gameDir));
        boolean folderValid = validation == null;
        boolean runtimeReady = isRuntimeReady();
        launchButton.setEnabled(folderValid && runtimeReady);

        String runtime = runtimeReady
                ? "Runtime files: terpasang"
                : "Runtime files: belum selesai disiapkan. Tunggu proses inisialisasi root filesystem, lalu buka ulang halaman ini.";
        statusText.setText((folderValid ? "File game: valid" : "File game: " + validation)
                + "\n" + runtime
                + "\nMode: tanpa Termux; backend x86 32-bit belum terverifikasi.");
    }

    private boolean isRuntimeReady() {
        RootFS rootFS = RootFS.find(requireContext());
        if (!rootFS.isValid()) return false;
        File root = rootFS.getRootDir();
        // Box64 is extracted by Winlator's GuestProgramLauncherComponent immediately
        // before the first Wine process is executed, so it is not a precondition here.
        File wine = new File(root, "opt/wine/bin/wine");
        return wine.isFile();
    }

    private void launchGame() {
        String gameDir = preferences.getString(KEY_GAME_DIR, "");
        String validation = validateGameFolder(new File(gameDir));
        if (validation != null) {
            setStatus("File game tidak valid: " + validation);
            refreshStatus();
            return;
        }
        if (!isRuntimeReady()) {
            setStatus("Runtime belum siap. Tunggu inisialisasi root filesystem selesai.");
            refreshStatus();
            return;
        }

        launchButton.setEnabled(false);
        statusText.setText("Menyiapkan container PES 2017...");
        ContainerManager manager = new ContainerManager(requireContext());
        int storedId = preferences.getInt(KEY_CONTAINER_ID, 0);
        Container container = manager.getContainerById(storedId);
        if (container != null) {
            launchInContainer(container, gameDir);
            return;
        }

        try {
            JSONObject data = new JSONObject();
            data.put("name", "PES 2017");
            data.put("screenSize", "1280x720");
            data.put("drives", Container.DEFAULT_DRIVES + "F:" + gameDir);
            manager.createContainerAsync(data, created -> {
                if (!isAdded()) return;
                if (created == null) {
                    launchButton.setEnabled(true);
                    setStatus("Gagal membuat Wine container. Periksa runtime dan ruang penyimpanan.");
                    return;
                }
                preferences.edit().putInt(KEY_CONTAINER_ID, created.id).apply();
                launchInContainer(created, gameDir);
            });
        }
        catch (JSONException e) {
            launchButton.setEnabled(true);
            setStatus("Gagal menyiapkan konfigurasi: " + e.getMessage());
        }
    }

    private void launchInContainer(Container container, String gameDir) {
        container.setDrives(Container.DEFAULT_DRIVES + "F:" + gameDir);
        container.saveData();

        File executable = new File(gameDir, "PES2017.exe");
        Intent intent = new Intent(requireActivity(), XServerDisplayActivity.class);
        intent.putExtra("container_id", container.id);
        intent.putExtra("exec_path", executable.getAbsolutePath());
        try {
            startActivity(intent);
            statusText.setText("Launcher mengirim PES2017.exe ke Wine. Jika aplikasi kembali atau gagal boot, simpan log runtime untuk diagnosis.");
        }
        catch (Exception e) {
            launchButton.setEnabled(true);
            setStatus("Tidak dapat memulai sesi Wine: " + e.getMessage());
        }
    }

    @Nullable
    private String validateGameFolder(File directory) {
        if (directory == null || !directory.isDirectory()) return "folder belum dipilih";
        File executable = new File(directory, "PES2017.exe");
        File dt00 = new File(directory, "dt00_win.cpk");
        File dt10 = new File(directory, "dt10_win.cpk");
        if (!executable.isFile()) return "PES2017.exe tidak ditemukan";
        if (!isPe32X86(executable)) return "PES2017.exe bukan PE32/x86 yang diharapkan";
        if (!hasCpkHeader(dt00)) return "dt00_win.cpk tidak ditemukan atau header CPK tidak valid";
        if (!hasCpkHeader(dt10)) return "dt10_win.cpk tidak ditemukan atau header CPK tidak valid";
        return null;
    }

    private boolean isPe32X86(File file) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            if (raf.length() < 0x40) return false;
            byte[] dos = new byte[0x40];
            raf.readFully(dos);
            if (dos[0] != 'M' || dos[1] != 'Z') return false;
            long peOffset = readU32(dos, 0x3c);
            if (peOffset < 0x40 || peOffset + 26 > raf.length()) return false;
            raf.seek(peOffset);
            byte[] header = new byte[26];
            raf.readFully(header);
            return header[0] == 'P' && header[1] == 'E'
                    && header[2] == 0 && header[3] == 0
                    && readU16(header, 4) == 0x014c
                    && readU16(header, 24) == 0x010b;
        }
        catch (IOException e) {
            return false;
        }
    }

    private boolean hasCpkHeader(File file) {
        if (!file.isFile() || file.length() < 4) return false;
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            return raf.read() == 'C' && raf.read() == 'P'
                    && raf.read() == 'K' && raf.read() == ' ';
        }
        catch (IOException e) {
            return false;
        }
    }

    private static int readU16(byte[] data, int offset) {
        return (data[offset] & 0xff) | ((data[offset + 1] & 0xff) << 8);
    }

    private static long readU32(byte[] data, int offset) {
        return ((long)data[offset] & 0xff)
                | (((long)data[offset + 1] & 0xff) << 8)
                | (((long)data[offset + 2] & 0xff) << 16)
                | (((long)data[offset + 3] & 0xff) << 24);
    }

    private void setStatus(String message) {
        if (statusText != null) statusText.setText(message);
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }

    private void addSpaced(LinearLayout parent, View child, int topDp) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(topDp);
        parent.addView(child, params);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
