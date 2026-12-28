package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Hidden apps, behind the fingerprint or the code of the phone. */
public final class HiddenActivity extends Activity {
    private boolean open;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        KeyguardManager k = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        Intent ask = k.createConfirmDeviceCredentialIntent("Скрытые приложения", "Подтверди, что это ты");
        // no lock on the phone: nothing to ask for
        if (ask == null) show();
        else if (b == null) startActivityForResult(ask, 1);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result == RESULT_OK) show();
        else finish();
    }

    /** Left the screen: the next time it asks again. */
    @Override
    protected void onStop() {
        super.onStop();
        if (open) finish();
    }

    private void show() {
        open = true;
        Ui ui = new Ui(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        ui.head(body, "Скрытые приложения");
        int n = 0;
        for (App a : Store.get(this).apps) {
            if (!Fix.load(this, a.key).hidden) continue;
            n++;
            LinearLayout c = ui.card(body), r = ui.row();
            ImageView i = new ImageView(this);
            i.setImageBitmap(a.icon);
            r.addView(i, new LinearLayout.LayoutParams(ui.px(48), ui.px(48)));
            TextView t = ui.text(a.label, 17, ui.p.text, true);
            t.setPadding(ui.px(14), 0, ui.px(8), 0);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            r.setMinimumHeight(ui.px(56));
            r.setOnClickListener(v -> {
                try {
                    ((LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE)).startMainActivity(a.name, a.user, null, null);
                } catch (RuntimeException e) {
                    Store.get(this).rescan();
                }
            });
            r.addView(ui.button("Вернуть", false, v -> {
                Fix f = Fix.load(this, a.key);
                f.hidden = false;
                f.save(this, a.key);
                Store.get(this).rescan();
                body.post(this::show);
            }));
            c.addView(r);
        }
        if (n == 0) {
            TextView t = ui.text("Пока пусто.\n\nЧтобы скрыть приложение, задержи на нём палец и выбери «Настроить иконку».", 16, ui.onPage(), false);
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            t.setPadding(ui.px(16), ui.px(40), ui.px(16), 0);
            body.addView(t);
        }
        setContentView(outer[0]);
        ui.enter(body);
    }
}
