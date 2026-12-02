
package org.nx2a;

import android.app.NativeActivity;
import android.os.Bundle;
import java.nio.charset.StandardCharsets;

/** Optional Java text entry and NSP settings shortcut registration. */
public class GameActivity extends NativeActivity {
    private final GameKeyboard keyboard = new GameKeyboard(this);

@Override
@Override
protected void onCreate(Bundle state) {
    super.onCreate(state);

    // Register the Settings shortcut in the launcher's long-press menu.
    NspSettingsActivity.publishShortcut(this);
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
