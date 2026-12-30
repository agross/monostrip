package de.therightstuff.monostrip;

import android.view.WindowInsetsController;
import java.util.regex.*;

final class BarTint {
    static final String PREFIX = "onSystemBarAttributesChanged displayId=0 ";
    private static final Pattern EVENT = Pattern.compile("^" + PREFIX + "appearance=(-?[0-9]+)(?: |$)");

    static Boolean parse(String line) {
        Matcher match = EVENT.matcher(line);
        if (!match.find()) return null;
        try {
            int flags = Integer.parseInt(match.group(1));
            return (flags & WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS) != 0;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
