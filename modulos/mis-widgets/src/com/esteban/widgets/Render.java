package com.esteban.widgets;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Calendar;

/** Draws the widgets as bitmaps: black card, accent-coloured numbers. */
final class Render {
    private Render() {}

    private static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    private static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);

    static String thousands(int n) {
        DecimalFormatSymbols sy = new DecimalFormatSymbols();
        sy.setGroupingSeparator('.');
        sy.setDecimalSeparator(',');
        return new DecimalFormat("#,###", sy).format(n);
    }

    static String oneDecimal(double v) {
        DecimalFormatSymbols sy = new DecimalFormatSymbols();
        sy.setDecimalSeparator(',');
        return new DecimalFormat("0.0", sy).format(v);
    }

    static String duration(long ms) {
        long min = ms / 60000;
        long h = min / 60, m = min % 60;
        if (h == 0) return m + " min";
        if (m == 0) return h + " h";
        return h + " h " + m + " min";
    }

    private static Paint text(float size, int color, Typeface tf) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(tf);
        return p;
    }

    private static Canvas card(Bitmap b, float dp) {
        Canvas c = new Canvas(b);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Theme.BG);
        float r = 24 * dp;
        c.drawRoundRect(new RectF(0, 0, b.getWidth(), b.getHeight()), r, r, bg);
        return c;
    }

    private static void ring(Canvas c, float cx, float cy, float r, float stroke, int color, float progress) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
        p.setColor(Theme.withAlpha(color, Theme.TRACK_ALPHA));
        c.drawOval(o, p);
        float sweep = 360f * Math.max(0f, Math.min(1f, progress));
        if (sweep > 0.5f) {
            p.setColor(color);
            c.drawArc(o, -90, sweep, false, p);
        }
    }

    private static void dot(Canvas c, float x, float y, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    // ---------------------------------------------------------------- Small steps (2x2, Mi Health style)

    static Bitmap stepsSmall(Context ctx, int w, int h, float dp, Data.Steps s) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = card(b, dp);
        int a = Theme.stepsColor(ctx);
        float pad = Math.min(w, h) * 0.13f;
        // Ring in the top-left corner, like the original widget
        float D = Math.min(w, h) * 0.40f;
        float stroke = D * 0.17f;
        float r = D / 2f - stroke / 2f;
        ring(c, pad + D / 2f, pad + D / 2f, r, stroke, a, s.total / (float) Theme.stepGoal(ctx));
        // "Pasos" label and the big number at the bottom
        Paint big = text(Math.min(w, h) * 0.215f, a, BOLD);
        String n = s.ok ? thousands(s.total) : "--";
        float maxW = w - 2 * pad;
        while (big.measureText(n) > maxW && big.getTextSize() > 10 * dp) big.setTextSize(big.getTextSize() - dp);
        float yNum = h - pad;
        Paint lab = text(Math.min(w, h) * 0.095f, Theme.LABEL, MED);
        c.drawText("Pasos", pad, yNum - big.getTextSize() * 1.05f, lab);
        c.drawText(n, pad, yNum, big);
        return b;
    }

    // ---------------------------------------------------------------- Activity

    static Bitmap activity(Context ctx, int w, int h, float dp, Data.Steps s) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = card(b, dp);
        int a = Theme.stepsColor(ctx);
        int c1 = a, c2 = Theme.lighten(a, 0.38f), c3 = Theme.darken(a, 0.30f);
        int goal = Theme.stepGoal(ctx);
        double km = s.total * 0.70 / 1000.0;
        int kcal = (int) Math.round(s.total * 0.04);
        int activeMin = (int) (s.activeMs / 60000);

        if (w < h * 1.55f) return stepsSmall(ctx, w, h, dp, s); // resized to a square: small style
        float pad = 16 * dp;
        boolean compact = false;
        float D = compact ? Math.min(w - 2 * pad, h * 0.58f) : h - 2 * pad;
        float cx = compact ? w / 2f : pad + D / 2f;
        float cy = compact ? pad + D / 2f : h / 2f;
        float stroke = D * 0.118f, gap = stroke * 0.30f;
        float r1 = D / 2f - stroke / 2f, r2 = r1 - stroke - gap, r3 = r2 - stroke - gap;
        ring(c, cx, cy, r1, stroke, c1, s.total / (float) goal);
        ring(c, cx, cy, r2, stroke, c2, activeMin / 30f);
        ring(c, cx, cy, r3, stroke, c3, s.activeHours / 10f);

        if (!s.ok) {
            Paint m = text(12 * dp, Theme.LABEL, REG);
            c.drawText("Sin datos de pasos", compact ? pad : cx + D / 2f + 14 * dp, h / 2f, m);
            return b;
        }

        if (compact) {
            Paint big = text(26 * dp, a, BOLD);
            String n = thousands(s.total);
            float tw = big.measureText(n);
            c.drawText(n, (w - tw) / 2f, h - pad - 4 * dp, big);
            return b;
        }

        float x0 = pad + D + 18 * dp;
        float right = w - pad;
        // Big step number + "pasos"
        Paint big = text(34 * dp, a, BOLD);
        String n = thousands(s.total);
        float yBig = pad + 30 * dp;
        c.drawText(n, x0, yBig, big);
        Paint unit = text(13 * dp, Theme.LABEL, MED);
        c.drawText(" pasos", x0 + big.measureText(n), yBig, unit);

        // Three detail rows, each with the colour of its ring
        float row = 18 * dp, y = yBig + 22 * dp;
        Paint val = text(13.5f * dp, a, MED);
        Paint lab = text(12.5f * dp, Theme.LABEL, REG);
        String[][] rows = {
                {oneDecimal(km) + " km", "  ·  " + thousands(kcal) + " kcal"},
                {activeMin + " min", "  activo"},
                {s.activeHours + " h", "  en movimiento"}};
        int[] cols = {c1, c2, c3};
        for (int i = 0; i < 3; i++) {
            dot(c, x0 + 4 * dp, y - 4.5f * dp, 3.6f * dp, cols[i]);
            val.setColor(cols[i]);
            c.drawText(rows[i][0], x0 + 13 * dp, y, val);
            c.drawText(rows[i][1], x0 + 13 * dp + val.measureText(rows[i][0]), y, lab);
            y += row;
        }

        // Hourly bars along the bottom
        float barTop = y - 6 * dp, barBottom = h - pad;
        float bh = barBottom - barTop;
        if (bh > 8 * dp) {
            int max = 1;
            for (int v : s.hourly) max = Math.max(max, v);
            int nowH = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            float slot = (right - x0) / 24f, bw = slot * 0.58f;
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 24; i++) {
                float hh = Math.max(2 * dp, bh * s.hourly[i] / (float) max);
                float bx = x0 + i * slot + (slot - bw) / 2f;
                bp.setColor(i == nowH ? a : (i < nowH ? Theme.withAlpha(a, 0x8C) : Theme.withAlpha(a, 0x26)));
                c.drawRoundRect(new RectF(bx, barBottom - hh, bx + bw, barBottom), bw / 2f, bw / 2f, bp);
            }
        }
        return b;
    }

    // ---------------------------------------------------------------- Usage

    static Bitmap usage(Context ctx, int w, int h, float dp, Data.Usage u) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = card(b, dp);
        int a = Theme.totalColor(ctx);
        float pad = 16 * dp;

        Paint lab = text(12.5f * dp, Theme.LABEL, MED);
        c.drawText("Tiempo de uso", pad, pad + 12 * dp, lab);
        Paint today = text(12.5f * dp, Theme.LABEL, REG);
        c.drawText("hoy", w - pad - today.measureText("hoy"), pad + 12 * dp, today);

        if (!u.ok) {
            Paint m = text(13 * dp, Theme.LABEL, REG);
            c.drawText("Falta el permiso de uso: toca aquí", pad, h / 2f + 6 * dp, m);
            return b;
        }

        Paint big = text(30 * dp, a, BOLD);
        float yBig = pad + 46 * dp;
        c.drawText(duration(u.total), pad, yBig, big);

        int n = Math.min(4, u.top.size());
        if (n == 0) return b;
        long top = u.top.get(0).ms;
        int cols = w > 200 * dp ? 2 : 1;
        int rowsN = (int) Math.ceil(n / (double) cols);
        float gridTop = yBig + 12 * dp, gridBottom = h - pad;
        float cellH = (gridBottom - gridTop) / Math.max(1, Math.min(rowsN, 2));
        float cellW = (w - 2 * pad - (cols - 1) * 14 * dp) / cols;
        float icon = Math.min(30 * dp, cellH - 8 * dp);
        PackageManager pm = ctx.getPackageManager();
        Paint time = text(14 * dp, a, BOLD);
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < n && i < cols * 2; i++) {
            Data.AppTime t = u.top.get(i);
            int ac = Theme.appColor(ctx, i); // 1st red, 2nd orange, 3rd yellow, 4th green (editable)
            time.setColor(ac);
            track.setColor(Theme.withAlpha(ac, Theme.TRACK_ALPHA));
            fill.setColor(ac);
            int col = i % cols, row = i / cols;
            float x = pad + col * (cellW + 14 * dp);
            float yc = gridTop + row * cellH + cellH / 2f;
            // icon, clipped to a rounded square
            try {
                Drawable d = pm.getApplicationIcon(t.pkg);
                int save = c.save();
                Path clip = new Path();
                clip.addRoundRect(new RectF(x, yc - icon / 2f, x + icon, yc + icon / 2f), icon * 0.26f, icon * 0.26f, Path.Direction.CW);
                c.clipPath(clip);
                d.setBounds((int) x, (int) (yc - icon / 2f), (int) (x + icon), (int) (yc + icon / 2f));
                d.draw(c);
                c.restoreToCount(save);
            } catch (Throwable ignored) {
                dot(c, x + icon / 2f, yc, icon / 2f, Theme.withAlpha(a, 0x55));
            }
            float tx = x + icon + 10 * dp, barW = cellW - icon - 10 * dp;
            c.drawText(duration(t.ms), tx, yc - 1 * dp, time);
            float by = yc + 7 * dp, bhh = 5 * dp;
            c.drawRoundRect(new RectF(tx, by, tx + barW, by + bhh), bhh / 2f, bhh / 2f, track);
            float fw = Math.max(bhh, barW * t.ms / (float) top);
            c.drawRoundRect(new RectF(tx, by, tx + fw, by + bhh), bhh / 2f, bhh / 2f, fill);
        }
        return b;
    }
}
