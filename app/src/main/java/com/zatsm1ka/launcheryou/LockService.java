package com.zatsm1ka.launcheryou;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

/** Only switches the screen off. It asks for no events and cannot read the screen. */
public final class LockService extends AccessibilityService {
    private static LockService on;

    static boolean lock() { return on != null && Build.VERSION.SDK_INT >= 28 && on.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN); }

    static boolean ready() { return on != null; }

    @Override
    protected void onServiceConnected() { on = this; }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {}

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        on = null;
        super.onDestroy();
    }
}
