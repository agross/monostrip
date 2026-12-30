package de.therightstuff.monostrip;

import android.content.Context;
import android.content.res.Configuration;

public final class ThemeActivity extends Main {
    static int night;
    @Override protected void attachBaseContext(Context base) {
        Configuration config=new Configuration(base.getResources().getConfiguration());
        config.uiMode=(config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
        super.attachBaseContext(base.createConfigurationContext(config));
    }
}
