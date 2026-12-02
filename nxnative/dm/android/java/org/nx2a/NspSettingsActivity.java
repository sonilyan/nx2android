
package org.nx2a;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class NspSettingsActivity extends Activity {
    public static final String EXTRA_LAUNCH_GAME =
        "org.nx2a.extra.LAUNCH_GAME";
    private static final int REQUEST_STORAGE_SETTINGS = 42;
    private static final int REQUEST_STORAGE_PERMISSION = 43;

    private static final int PICK_BASE = 0;
    private static final int PICK_UPDATE = 1;
    private static final int PICK_DLC = 2;

    private String base = "";
    private String update = "";
    private final ArrayList<String> dlcs = new ArrayList<>();

    private LinearLayout content;
    private int pendingType;
    private int pendingIndex = -1;
    private File pendingDir;

    // Register the Settings shortcut in the launcher's long-press menu.
    public static void publishShortcut(Context context) {
        if (Build.VERSION.SDK_INT < 25) return;

        ShortcutManager manager =
            (ShortcutManager) context.getSystemService(
                Context.SHORTCUT_SERVICE);

        if (manager == null) return;

        Intent intent = new Intent(
            context, NspSettingsActivity.class);
        intent.setAction("org.nx2a.action.NSP_SETTINGS");
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK |
            Intent.FLAG_ACTIVITY_CLEAR_TOP);

        ShortcutInfo shortcut =
            new ShortcutInfo.Builder(context, "nsp-settings")
                .setShortLabel("Settings")
                .setLongLabel("Configure NSP files")
                .setIcon(Icon.createWithResource(
                    context, android.R.drawable.ic_menu_manage))
                .setActivity(new ComponentName(
                    context, NspSettingsActivity.class))
                .setIntent(intent)
                .build();

        manager.setDynamicShortcuts(
            Collections.singletonList(shortcut));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        loadConfig();
        render();
    }

    // Must match ANativeActivity's externalDataPath / g_root.
    private File configFile() {
        File dir = getExternalFilesDir(null);
        if (dir == null) dir = getFilesDir();

        if (!dir.exists()) dir.mkdirs();

        return new File(dir, "nsp.conf");
    }

    private void loadConfig() {
        File file = configFile();
        if (!file.isFile()) return;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    new FileInputStream(file),
                    StandardCharsets.UTF_8))) {

            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;

                int eq = line.indexOf('=');
                if (eq < 0) continue;

                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();

                if (key.equals("BASE")) {
                    base = value;
                } else if (key.equals("UPDATE")) {
                    update = value;
                } else if (key.equals("DLC") && !value.isEmpty()) {
                    if (dlcs.size() < 32) dlcs.add(value);
                }
            }
        } catch (Exception e) {
            Toast.makeText(this,
                "Cannot read nsp.conf: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(24));

        scroll.addView(content);

        TextView title = new TextView(this);
        title.setText("NSP Configuration");
        title.setTextSize(22);
        content.addView(title);

        TextView note = new TextView(this);
        note.setText(
            "Select files already stored on your device.\n" +
            "Files will not be copied or renamed.");
        note.setTextSize(14);
        note.setPadding(0, dp(8), 0, dp(12));
        content.addView(note);

        addFileRow("Base (required)", base, PICK_BASE, -1);
        addFileRow("Update (optional)", update, PICK_UPDATE, -1);

        TextView dlcTitle = new TextView(this);
        dlcTitle.setText("DLC (" + dlcs.size() + "/32)");
        dlcTitle.setTextSize(18);
        dlcTitle.setPadding(0, dp(20), 0, dp(6));
        content.addView(dlcTitle);

        for (int i = 0; i < dlcs.size(); i++) {
            addFileRow(
                "DLC " + (i + 1),
                dlcs.get(i),
                PICK_DLC,
                i);
        }

        Button addDlc = new Button(this);
        addDlc.setText("Add DLC");
        addDlc.setEnabled(dlcs.size() < 32);
        addDlc.setOnClickListener(v -> {
            if (dlcs.size() < 32) {
                startPicker(PICK_DLC, -1);
            }
        });
        content.addView(addDlc);

        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> saveConfig());
        content.addView(save);

        setContentView(scroll);
    }

    private void addFileRow(
        String label,
        String path,
        int type,
        int index
    ) {
        TextView heading = new TextView(this);
        heading.setText(label);
        heading.setTextSize(16);
        heading.setPadding(0, dp(16), 0, dp(3));
        content.addView(heading);

        TextView value = new TextView(this);
        value.setText(
            path.isEmpty() ? "(not selected)" : path);
        value.setTextIsSelectable(true);
        value.setTextSize(13);
        content.addView(value);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        Button browse = new Button(this);
        browse.setText("Browse");
        browse.setOnClickListener(v ->
            startPicker(type, index));
        buttons.addView(browse);

        if (type != PICK_BASE) {
            Button clear = new Button(this);
            clear.setText(
                type == PICK_DLC ? "Remove" : "Clear");

            clear.setOnClickListener(v -> {
                if (type == PICK_UPDATE) {
                    update = "";
                } else if (type == PICK_DLC &&
                           index >= 0 &&
                           index < dlcs.size()) {
                    dlcs.remove(index);
                }

                render();
            });

            buttons.addView(clear);
        }

        content.addView(buttons);
    }

    private void startPicker(int type, int index) {
        pendingType = type;
        pendingIndex = index;

        String current;

        if (type == PICK_BASE) {
            current = base;
        } else if (type == PICK_UPDATE) {
            current = update;
        } else if (index >= 0 && index < dlcs.size()) {
            current = dlcs.get(index);
        } else {
            current = "";
        }

        File start = current.isEmpty()
            ? null
            : new File(current).getParentFile();

        if (start == null) {
            start = Environment.getExternalStorageDirectory();
        }

        pendingDir = start;

        if (ensureStoragePermission()) {
            browse(pendingDir);
        }
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }

        return checkSelfPermission(
            Manifest.permission.READ_EXTERNAL_STORAGE)
            == PackageManager.PERMISSION_GRANTED;
    }

    private boolean ensureStoragePermission() {
        if (hasStoragePermission()) return true;

        if (Build.VERSION.SDK_INT >= 30) {
            new AlertDialog.Builder(this)
                .setTitle("Storage access required")
                .setMessage(
                    "Allow this app to access files so it can " +
                    "browse NSP files.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open Settings", (d, w) -> {
                    try {
                        Intent intent = new Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:" + getPackageName()));

                        startActivityForResult(
                            intent, REQUEST_STORAGE_SETTINGS);
                    } catch (Exception e) {
                        Intent intent = new Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));

                        startActivityForResult(
                            intent, REQUEST_STORAGE_SETTINGS);
                    }
                })
                .show();

            return false;
        }

        requestPermissions(
            new String[]{
                Manifest.permission.READ_EXTERNAL_STORAGE
            },
            REQUEST_STORAGE_PERMISSION);

        return false;
    }

    @Override
    protected void onActivityResult(
        int request,
        int result,
        Intent data
    ) {
        super.onActivityResult(request, result, data);

        if (request == REQUEST_STORAGE_SETTINGS) {
            if (hasStoragePermission()) {
                browse(pendingDir);
            } else {
                Toast.makeText(this,
                    "Storage permission was not granted",
                    Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(
        int request,
        String[] permissions,
        int[] results
    ) {
        super.onRequestPermissionsResult(
            request, permissions, results);

        if (request == REQUEST_STORAGE_PERMISSION) {
            if (results.length > 0 &&
                results[0] == PackageManager.PERMISSION_GRANTED) {
                browse(pendingDir);
            } else {
                Toast.makeText(this,
                    "Storage permission was not granted",
                    Toast.LENGTH_LONG).show();
            }
        }
    }

    private boolean supported(File file) {
        String name = file.getName().toLowerCase();

        if (pendingType == PICK_DLC) {
            return name.endsWith(".nsp");
        }

        return name.endsWith(".nsp") ||
               name.endsWith(".xci");
    }

    private void browse(File dir) {
        if (dir == null || !dir.isDirectory()) {
            Toast.makeText(this,
                "Directory is not accessible",
                Toast.LENGTH_SHORT).show();
            return;
        }

        File[] files = dir.listFiles();

        if (files == null) {
            Toast.makeText(this,
                "Cannot read " + dir,
                Toast.LENGTH_SHORT).show();
            return;
        }

        ArrayList<File> items = new ArrayList<>();

        File parent = dir.getParentFile();

        if (parent != null) {
            items.add(parent);
        }

        ArrayList<File> children = new ArrayList<>();

        for (File file : files) {
            if (file.isHidden()) continue;

            if (file.isDirectory() ||
                (file.isFile() && supported(file))) {
                children.add(file);
            }
        }

        Collections.sort(children, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }

                return a.getName().compareToIgnoreCase(
                    b.getName());
            }
        });

        items.addAll(children);

        String[] labels = new String[items.size()];

        for (int i = 0; i < items.size(); i++) {
            File file = items.get(i);

            if (parent != null && file.equals(parent)) {
                labels[i] = "../";
            } else {
                labels[i] = file.isDirectory()
                    ? file.getName() + "/"
                    : file.getName();
            }
        }

        new AlertDialog.Builder(this)
            .setTitle(dir.getAbsolutePath())
            .setItems(labels, (dialog, which) -> {
                File selected = items.get(which);

                if (parent != null && selected.equals(parent)) {
                    browse(selected);
                } else if (selected.isDirectory()) {
                    browse(selected);
                } else {
                    selectFile(selected);
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void selectFile(File file) {
        String path = file.getAbsolutePath();

        if (pendingType == PICK_BASE) {
            base = path;
        } else if (pendingType == PICK_UPDATE) {
            update = path;
        } else if (pendingType == PICK_DLC) {
            if (pendingIndex >= 0 &&
                pendingIndex < dlcs.size()) {
                dlcs.set(pendingIndex, path);
            } else {
                if (dlcs.size() >= 32) {
                    Toast.makeText(this,
                        "Maximum 32 DLC files",
                        Toast.LENGTH_SHORT).show();
                    return;
                }

                dlcs.add(path);
            }
        }

        render();
    }

    private void saveConfig() {
        if (base.isEmpty() || !new File(base).isFile()) {
            Toast.makeText(this,
                "Please select a valid Base file",
                Toast.LENGTH_LONG).show();
            return;
        }

        if (!update.isEmpty() &&
            !new File(update).isFile()) {
            Toast.makeText(this,
                "Update file does not exist",
                Toast.LENGTH_LONG).show();
            return;
        }

        for (String path : dlcs) {
            if (!new File(path).isFile()) {
                Toast.makeText(this,
                    "DLC file does not exist: " + path,
                    Toast.LENGTH_LONG).show();
                return;
            }
        }

        StringBuilder config = new StringBuilder();

        config.append("# NSP configuration for this APK\n");
        config.append(
            "# Absolute filesystem paths; no content:// URIs.\n");

        config.append("BASE=").append(base).append('\n');
        config.append("UPDATE=").append(update).append('\n');

        for (String path : dlcs) {
            config.append("DLC=").append(path).append('\n');
        }

        try (FileOutputStream out =
                 new FileOutputStream(configFile())) {

            out.write(config.toString().getBytes(
                StandardCharsets.UTF_8));

            out.flush();

            Toast.makeText(this,
                "NSP configuration saved",
                Toast.LENGTH_LONG).show();

            // Only restart the game when settings were opened
            // automatically during the first launch.
            if (getIntent().getBooleanExtra(
                    EXTRA_LAUNCH_GAME, false)) {

                Intent game = new Intent(
                    this,
                    GameActivity.class
                );

                startActivity(game);
            }

            finish();

        } catch (Exception e) {
            Toast.makeText(this,
                "Save failed: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    private int dp(int value) {
        return (int)(
            value * getResources().getDisplayMetrics().density
            + 0.5f);
    }
}
