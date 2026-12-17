package org.dx29.pes2017native;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

public final class MainActivity extends Activity {
    static { System.loadLibrary("pesnative"); }
    private static native String nativeStatus();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        TextView view = new TextView(this);
        view.setText(nativeStatus() + "\n\nThis is an early native porting framework. No game executable is bundled.");
        view.setTextSize(16);
        view.setPadding(28, 28, 28, 28);
        setContentView(view);
    }
}
