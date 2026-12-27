package com.esteban.widgets;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Settings screen: a colour for each element, step goal, previews and permission status. */
public class ConfigActivity extends Activity {
    private ImageView previewSteps, previewUsage;
    private TextView status;
    private LinearLayout colorRows, goals;
    private float dp;

    private static final int[] GOALS = {6000, 8000, 10000, 12000};

    /** Elements whose colour can be changed: label + preference key. */
    private static final String[][] ELEMENTS = {
            {"Pasos (número y anillo)", Theme.K_STEPS},
            {"Horas totales de uso", Theme.K_TOTAL},
            {"App más usada (1.ª)", Theme.K_APP[0]},
            {"2.ª app", Theme.K_APP[1]},
            {"3.ª app", Theme.K_APP[2]},
            {"4.ª app", Theme.K_APP[3]}};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        int pad = (int) (20 * dp);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF000000);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad * 3, pad, pad * 2);
        scroll.addView(root);

        TextView t = new TextView(this);
        t.setText("Mis Widgets");
        t.setTextSize(28);
        t.setTextColor(0xFFFFFFFF);
        root.addView(t);

        // Previews: small steps square next to nothing, usage card below
        previewSteps = new ImageView(this);
        LinearLayout.LayoutParams ps = new LinearLayout.LayoutParams((int) (150 * dp), (int) (150 * dp));
        ps.topMargin = (int) (16 * dp);
        root.addView(previewSteps, ps);
        previewUsage = new ImageView(this);
        LinearLayout.LayoutParams pu = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (160 * dp));
        pu.topMargin = (int) (12 * dp);
        root.addView(previewUsage, pu);

        root.addView(label("Colores (toca un círculo)"));
        colorRows = new LinearLayout(this);
        colorRows.setOrientation(LinearLayout.VERTICAL);
        root.addView(colorRows);

        root.addView(label("Meta de pasos"));
        goals = new LinearLayout(this);
        root.addView(goals);

        status = new TextView(this);
        status.setTextColor(0xFF8E8E93);
        status.setTextSize(14);
        status.setPadding(0, (int) (18 * dp), 0, 0);
        root.addView(status);

        LinearLayout add = new LinearLayout(this);
        int ac = Theme.stepsColor(this);
        add.addView(chip("+ Pasos pequeño", false, ac, v -> pin(StepsWidget.class)));
        add.addView(chip("+ Actividad", false, ac, v -> pin(ActivityWidget.class)));
        add.addView(chip("+ Uso", false, ac, v -> pin(UsageWidget.class)));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        al.topMargin = (int) (14 * dp);
        root.addView(add, al);

        Button perm = new Button(this);
        perm.setText("Permiso de tiempo de uso");
        perm.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        root.addView(perm);

        setContentView(scroll);
    }

    private TextView label(String s) {
        TextView l = new TextView(this);
        l.setText(s);
        l.setTextColor(0xFF8E8E93);
        l.setTextSize(14);
        l.setPadding(0, (int) (18 * dp), 0, (int) (6 * dp));
        return l;
    }

    private Button chip(String text, boolean selected, int color, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(selected ? 0xFF000000 : color);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(40);
        g.setColor(selected ? color : 0xFF1C1C1E);
        btn.setBackground(g);
        btn.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.rightMargin = 12;
        btn.setLayoutParams(lp);
        return btn;
    }

    /** One row: element name in its current colour + a line of colour circles. */
    private View colorRow(String name, String key, int current) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, (int) (8 * dp), 0, (int) (4 * dp));
        TextView n = new TextView(this);
        n.setText(name);
        n.setTextSize(15);
        n.setTextColor(current);
        box.addView(n);
        LinearLayout circles = new LinearLayout(this);
        circles.setPadding(0, (int) (6 * dp), 0, 0);
        int size = (int) (32 * dp);
        for (int i = 0; i < Theme.PALETTE.length; i++) {
            final int col = Theme.PALETTE[i];
            View c = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(col);
            boolean sel = (col == current);
            g.setStroke((int) ((sel ? 3 : 1) * dp), sel ? 0xFFFFFFFF : 0xFF3A3A3C);
            c.setBackground(g);
            c.setContentDescription(Theme.PAL_NAMES[i]);
            if (sel) { c.setScaleX(1.12f); c.setScaleY(1.12f); }
            c.setOnClickListener(v -> {
                Theme.setColor(this, key, col);
                changed();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.rightMargin = (int) (9 * dp);
            circles.addView(c, lp);
        }
        box.addView(circles);
        return box;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        colorRows.removeAllViews();
        for (String[] e : ELEMENTS) {
            int cur;
            if (e[1].equals(Theme.K_STEPS)) cur = Theme.stepsColor(this);
            else if (e[1].equals(Theme.K_TOTAL)) cur = Theme.totalColor(this);
            else cur = Theme.appColor(this, Integer.parseInt(e[1].substring(e[1].length() - 1)));
            colorRows.addView(colorRow(e[0], e[1], cur));
        }
        int goal = Theme.stepGoal(this);
        goals.removeAllViews();
        for (int g : GOALS) {
            goals.addView(chip(Render.thousands(g), g == goal, Theme.stepsColor(this), v -> {
                Theme.prefs(this).edit().putInt("goal", g).apply();
                changed();
            }));
        }
        int w = getResources().getDisplayMetrics().widthPixels - (int) (40 * dp);
        int h = (int) (160 * dp);
        int sq = (int) (150 * dp);
        Data.Steps s = Data.steps(this);
        Data.Usage u = Data.usage(this);
        previewSteps.setImageBitmap(Render.stepsSmall(this, sq, sq, dp, s));
        previewUsage.setImageBitmap(Render.usage(this, w, h, dp, u));
        AppOpsManager ao = getSystemService(AppOpsManager.class);
        boolean usageOk = ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName())
                == AppOpsManager.MODE_ALLOWED;
        status.setText("Pasos: " + (s.ok ? "OK" : "sin acceso") + "    Tiempo de uso: " + (usageOk ? "OK" : "falta permiso"));
    }

    private void pin(Class<?> provider) {
        try {
            android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(this);
            if (m.isRequestPinAppWidgetSupported()) {
                m.requestPinAppWidget(new android.content.ComponentName(this, provider), null, null);
            } else {
                android.widget.Toast.makeText(this, "Mantén pulsado el inicio → Widgets → Mis Widgets", android.widget.Toast.LENGTH_LONG).show();
            }
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, "Mantén pulsado el inicio → Widgets → Mis Widgets", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void changed() {
        new Thread(() -> Updater.updateAll(getApplicationContext())).start();
        refresh();
    }
}
