
package org.nx2a;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * Ordinary Java launcher.
 *
 * Never use NativeActivity as the entry point for NSP configuration:
 * NativeActivity's native onDestroy() terminates the process.
 */
public class LauncherActivity extends Activity {

    private static final String META_GAME_ACTIVITY =
        "org.nx2a.GAME_ACTIVITY";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        if (hasUsableNspConfig()) {
            if (!launchGame(this)) {
                openSettings();
            }
        } else {
            openSettings();
        }

        finish();
    }

    private void openSettings() {
        Intent intent = new Intent(this, NspSettingsActivity.class);
        intent.putExtra(NspSettingsActivity.EXTRA_LAUNCH_GAME, true);
        startActivity(intent);
    }

    /**
     * Check the basic configuration before entering NativeActivity.
     * Native code still performs its own full NSP validation.
     */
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
        int baseCount = 0;
        int updateCount = 0;

        ArrayList<String> dlcs = new ArrayList<>();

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
                    if (++baseCount > 1) {
                        return false;
                    }
                    base = value;

                } else if (key.equals("UPDATE")) {
                    if (++updateCount > 1) {
                        return false;
                    }
                    update = value;

                } else if (key.equals("DLC") && !value.isEmpty()) {
                    if (dlcs.size() >= 32) {
                        return false;
                    }
                    dlcs.add(value);
                }
            }

        } catch (Exception e) {
            return false;
        }

        if (base.isEmpty()) {
            return false;
        }

        if (!isValidFile(base)) {
            return false;
        }

        if (!update.isEmpty() && !isValidFile(update)) {
            return false;
        }

        for (String path : dlcs) {
            if (!isValidFile(path)) {
                return false;
            }
        }

        return true;
    }

    private boolean isValidFile(String path) {
        File file = new File(path);
        return file.isAbsolute() && file.isFile() && file.canRead();
    }

    /**
     * Launch the actual NativeActivity selected by the port build.
     * This also handles ExternalActivity / KeyboardExternalActivity.
     */
    public static boolean launchGame(Activity activity) {
        try {
            ComponentName launcher = new ComponentName(
                activity,
                LauncherActivity.class
            );

            ActivityInfo info = activity.getPackageManager()
                .getActivityInfo(
                    launcher,
                    PackageManager.GET_META_DATA
                );

            String gameActivity = info.metaData == null
                ? null
                : info.metaData.getString(META_GAME_ACTIVITY);

            if (gameActivity == null || gameActivity.isEmpty()) {
                Toast.makeText(activity,
                    "Game Activity configuration is missing",
                    Toast.LENGTH_LONG).show();
                return false;
            }

            Intent intent = new Intent();
            intent.setClassName(activity, gameActivity);
            activity.startActivity(intent);

            return true;

        } catch (Exception e) {
            Toast.makeText(activity,
                "Cannot launch game: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
            return false;
        }
    }
}
