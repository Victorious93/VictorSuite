// VictorSuite: based on TermuxFloatActivity from Victorious93/VictorFloat (termux/termux-float, GPLv3) @ c01283f.
package com.termux.victor.floating;

import android.app.Activity;
import android.content.Intent;

/**
 * Starts the built-in floating terminal ({@link TermuxFloatService}) and finishes at once.
 * Not exported: only VictorSuite's own drawer entry opens it.
 */
public class FloatLauncherActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        startService(new Intent(this, TermuxFloatService.class));
        finish();
    }
}
