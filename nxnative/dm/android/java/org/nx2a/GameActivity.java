
package org.nx2a;

import android.app.NativeActivity;
import android.os.Bundle;
import java.nio.charset.StandardCharsets;
import android.content.Intent;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
/** Optional Java text entry and NSP settings shortcut registration. */
public class GameActivity extends NativeActivity {
    private final GameKeyboard keyboard = new GameKeyboard(this);

@Override
protected void onCreate(Bundle state) {
    super.onCreate(state);

    NspSettingsActivity.publishShortcut(this);

    // Missing or invalid NSP configuration:
    // open the settings screen instead of leaving the user at the launcher.
    if (!hasUsableNspConfig()) {
        Intent intent = new Intent(this, NspSettingsActivity.class);
        intent.putExtra(
            NspSettingsActivity.EXTRA_LAUNCH_GAME,
            true
        );

        startActivity(intent);
        finish();
    }
}
private boolean hasUsableNspConfig() {
    File dir = getExternalFilesDir(null);
    if (dir == null) {
        dir = getFilesDir();
    }

    File config = new File(dir, "nsp.conf");
    if (!config.isFile()) {
        return false;
    }

    String base = "";
    String update = "";
    java.util.ArrayList<String> dlcs =
        new java.util.ArrayList<>();

    try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(
                new FileInputStream(config),
                StandardCharsets.UTF_8))) {

        String line;

        while ((line = reader.readLine()) != null) {
            line = line.trim();

            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }

            int eq = line.indexOf('=');
            if (eq < 0) {
                continue;
            }

            String key = line.substring(0, eq).trim();
            String value = line.substring(eq + 1).trim();

            if (key.equals("BASE")) {
                base = value;
            } else if (key.equals("UPDATE")) {
                update = value;
            } else if (key.equals("DLC") && !value.isEmpty()) {
                dlcs.add(value);
            }
        }
    } catch (Exception e) {
        return false;
    }

    if (base.isEmpty() || !new File(base).isFile()) {
        return false;
    }

    if (!update.isEmpty() && !new File(update).isFile()) {
        return false;
    }

    for (String path : dlcs) {
        if (!new File(path).isFile()) {
            return false;
        }
    }

    return true;
}
    private static String text(byte[] value) {
        return value == null
            ? ""
            : new String(value, StandardCharsets.UTF_8);
    }

    public byte[] readKeyboard(
        byte[] title,
        byte[] subtitle,
        byte[] guide,
        byte[] initial,
        int min,
        int max
    ) {
        return keyboard.read(
            text(title),
            text(subtitle),
            text(guide),
            text(initial),
            min,
            max);
    }

    @Override
    protected void onResume() {
        super.onResume();
        keyboard.pause(false);
    }

    @Override
    protected void onPause() {
        keyboard.pause(true);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        keyboard.pause(true);
        super.onDestroy();
    }
}
