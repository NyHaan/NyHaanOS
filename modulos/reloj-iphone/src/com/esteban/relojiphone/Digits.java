package com.esteban.relojiphone;

import android.graphics.*;

/** Numeros altos de grosor constante, dibujados a mano. Origen: centro horizontal, borde superior. */
final class Digits {
    static final float MIN_H = 200f, FULL_H = 850f;

    static Path build(String s, float h) {
        float f = Math.max(0, Math.min(1, (h - MIN_H) / (FULL_H - MIN_H)));
        float sw = 28f + 24f * f, dw = 146f + 60f * f, gap = 20f + 8f * f, dot = 19f + 12f * f;
        float total = 0;
        for (int i = 0; i < s.length(); i++) total += width(s.charAt(i), dw, dot) + (i > 0 ? gap : 0);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(sw);
        pen.setStrokeJoin(Paint.Join.MITER);
        pen.setStrokeMiter(12f);
        Path out = new Path();
        out.setFillType(Path.FillType.EVEN_ODD); // Path.op devuelve par-impar: asi quedan los huecos
        float x = -total / 2f;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            float w = width(ch, dw, dot);
            Path g = new Path();
            if (ch == ':') {
                float d = Math.min(105f, h * 0.18f);
                g.addCircle(w / 2, h / 2 - d, dot, Path.Direction.CW);
                g.addCircle(w / 2, h / 2 + d, dot, Path.Direction.CW);
            } else {
                for (Path c : lines(ch, w - sw, h - sw)) {
                    c.offset(sw / 2, sw / 2);
                    Path o = new Path();
                    pen.getFillPath(c, o);
                    g.op(o, Path.Op.UNION);
                }
                Path box = new Path();
                box.addRect(0, 0, w, h, Path.Direction.CW);
                g.op(box, Path.Op.INTERSECT); // puntas planas
            }
            g.offset(x, 0);
            out.addPath(g);
            x += w + gap;
        }
        return out;
    }

    private static Typeface face;

    /** Letra tipo San Francisco: Interscaled de la ROM, engrosada y con esquinas suaves. */
    static Typeface face() {
        if (face == null) try { face = Typeface.createFromFile("/product/fonts/Interscaled-Medium.otf"); } catch (Throwable t) { }
        if (face == null || face == Typeface.DEFAULT) face = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        return face;
    }

    static final float CLASSIC_H = 252f;

    private static float[][][] outline; // [numero][contorno] = x,y,x,y... (alto 1, y hacia abajo)

    /** Franjas (de arriba 0 a abajo 1) que casi no se estiran: curvas y trazos horizontales. */
    private static final float[][] KEEP = {
        {0, .22f, .78f, 1}, {0, .30f}, {0, .27f, .95f, 1}, {0, .20f, .38f, .58f, .80f, 1}, {.70f, .82f},
        {0, .05f, .33f, .54f, .78f, 1}, {0, .20f, .36f, .58f, .79f, 1}, {0, .05f}, {0, .18f, .38f, .60f, .81f, 1}, {0, .21f, .42f, .64f, .80f, 1}};

    private static float[][][] outline() throws java.io.IOException {
        if (outline != null) return outline;
        float[][][] o = new float[10][][];
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                Digits.class.getClassLoader().getResourceAsStream("assets/numeros.txt")))) {
            for (int i = 0; i < 10; i++) {
                String[] cs = r.readLine().split("\\|");
                o[i] = new float[cs.length][];
                for (int j = 0; j < cs.length; j++) {
                    String[] n = cs[j].trim().split("[ ,]");
                    o[i][j] = new float[n.length];
                    for (int k = 0; k < n.length; k++) o[i][j][k] = Float.parseFloat(n[k]);
                }
            }
        }
        return outline = o;
    }

    /** Tabla de estirado vertical: 0..1 -> 0..tall, suave y sin deformar curvas ni horizontales. */
    private static float[] stretch(int digit, float base, float tall) {
        final int n = 240;
        float[] slope = new float[n], t = new float[n + 1];
        float[] keep = KEEP[digit];
        float kept = 0;
        for (int i = 0; i < keep.length; i += 2) kept += keep[i + 1] - keep[i];
        float k = tall / base, slow = Math.min(k, 1f + (k - 1f) * 0.21f);
        float fast = (k - kept * slow) / (1f - kept);
        for (int i = 0; i < n; i++) {
            float y = (i + .5f) / n;
            slope[i] = fast;
            for (int j = 0; j < keep.length; j += 2) if (y >= keep[j] && y <= keep[j + 1]) slope[i] = slow;
        }
        for (int pass = 0; pass < 3; pass++) { // suavizar los cambios
            float[] q = new float[n];
            for (int i = 0; i < n; i++) {
                float a = 0; int c = 0;
                for (int j = Math.max(0, i - 9); j <= Math.min(n - 1, i + 9); j++) { a += slope[j]; c++; }
                q[i] = a / c;
            }
            slope = q;
        }
        for (int i = 0; i < n; i++) t[i + 1] = t[i] + slope[i];
        for (int i = 0; i <= n; i++) t[i] = t[i] / t[n] * tall;
        return t;
    }

    private static float map(float[] t, float y) {
        int n = t.length - 1;
        if (y <= 0) return y * (t[1] - t[0]) * n;
        if (y >= 1) return t[n] + (y - 1) * (t[n] - t[n - 1]) * n;
        int i = Math.min(n - 1, (int) (y * n));
        return t[i] + (t[i + 1] - t[i]) * (y * n - i);
    }

    /** La letra del reloj clasico a cualquier alto, con el grosor constante. */
    static Path font(String s, float h) throws java.io.IOException {
        if (h <= CLASSIC_H + 12) return classic(s, h);
        float[][][] o = outline();
        float u = Math.min(1f, h / CLASSIC_H), f = Math.max(0, Math.min(1, (h - CLASSIC_H) / 600f));
        float sw = (47f + 7f * f) * u, thin = 5f * u, base = (CLASSIC_H - 47f) * u, tall = h - sw;
        float gap = (19f + 3f * f) * u, dot = (29f + 3f * f) * u, x = 0;
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setStyle(Paint.Style.FILL_AND_STROKE);
        float soft = 12f * u; // redondeo de las esquinas
        pen.setStrokeMiter(2.6f);
        Path out = new Path();
        out.setFillType(Path.FillType.EVEN_ODD);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (i > 0) x += gap;
            Path g = new Path();
            if (ch == ':') {
                float d = (64f + 50f * f) * u;
                g.addCircle(x + dot, h / 2 - d, dot, Path.Direction.CW);
                g.addCircle(x + dot, h / 2 + d, dot, Path.Direction.CW);
                x += dot * 2;
            } else {
                float[] t = stretch(ch - '0', base, tall);
                Path raw = new Path();
                float max = 0;
                for (float[] c : o[ch - '0']) {
                    for (int k = 0; k < c.length; k += 2) {
                        float px = x + sw / 2 + c[k] * base, py = sw / 2 + map(t, c[k + 1]);
                        max = Math.max(max, px);
                        if (k == 0) raw.moveTo(px, py); else raw.lineTo(px, py);
                    }
                    raw.close();
                }
                Path hard = new Path();
                pen.setStrokeJoin(Paint.Join.MITER);
                pen.setStrokeWidth(sw - thin - soft);
                pen.getFillPath(raw, hard);
                hard.op(new Path(), Path.Op.UNION);
                pen.setStrokeJoin(Paint.Join.ROUND);
                pen.setStrokeWidth(soft);
                pen.setStyle(Paint.Style.STROKE);
                pen.getFillPath(hard, g);
                pen.setStyle(Paint.Style.FILL_AND_STROKE);
                g.op(hard, Path.Op.UNION);
                x = max + sw / 2;
            }
            out.addPath(g);
        }
        out.offset(-x / 2, 0);
        return out;
    }

    /** Reloj clasico de iPhone (9:41): proporcion normal, grueso. */
    static Path classic(String s, float h) {
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(face());
        tp.setTextSize(1000f);
        Rect one = new Rect();
        tp.getTextBounds("4", 0, 1, one);
        float fat = h * 0.046f;
        tp.setTextSize(1000f * (h - fat) / one.height());
        tp.setLetterSpacing(-0.012f);
        Path raw = new Path(), out = new Path();
        tp.getTextPath(s, 0, s.length(), 0, h - fat / 2, raw);
        RectF b = new RectF();
        raw.computeBounds(b, true);
        raw.offset(-b.centerX(), 0);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setStyle(Paint.Style.FILL_AND_STROKE);
        pen.setStrokeWidth(fat);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.getFillPath(raw, out);
        out.op(new Path(), Path.Op.UNION);
        return out;
    }

    private static float width(char c, float dw, float dot) {
        return c == ':' ? dot * 2 + 4f : c == '1' ? dw * 0.52f : dw;
    }

    private static RectF oval(float l, float t, float r, float b) { return new RectF(l, t, r, b); }

    private static Path[] lines(char c, float w, float h) {
        Path p = new Path(), q = null;
        float ry = Math.min(w * 0.60f, h * 0.24f), m;
        switch (c) {
            case '0':
                ry = Math.min(w * 0.66f, h / 2);
                p.addRoundRect(oval(0, 0, w, h), w / 2, ry, Path.Direction.CW);
                break;
            case '1':
                p.moveTo(-w * 0.9f, w * 1.49f); p.lineTo(w, 0); p.lineTo(w, h * 1.1f);
                break;
            case '2':
                p.arcTo(oval(0, 0, w, 2 * ry), 180, 180, true);
                p.cubicTo(w, ry + (h - ry) * 0.42f, 0, h - (h - ry) * 0.46f, 0, h);
                p.lineTo(w * 1.2f, h);
                break;
            case '3':
                m = h * 0.475f; ry = Math.min(w * 0.60f, m / 2);
                p.arcTo(oval(0, 0, w, 2 * ry), 180, 180, true);
                p.lineTo(w, m - ry);
                p.arcTo(oval(0, m - 2 * ry, w, m), 0, 90, false);
                p.lineTo(w * 0.32f, m);
                q = new Path();
                q.moveTo(w * 0.32f, m); q.lineTo(w / 2, m);
                q.arcTo(oval(0, m, w, m + 2 * ry), 270, 90, false);
                q.lineTo(w, h - ry);
                q.arcTo(oval(0, h - 2 * ry, w, h), 0, 180, false);
                break;
            case '4':
                p.moveTo(w * 0.76f, h * 1.1f); p.lineTo(w * 0.76f, -h * 0.1f);
                q = new Path();
                q.moveTo(w * 0.748f, -h * 0.07f); q.lineTo(0, h * 0.70f); q.lineTo(w * 1.2f, h * 0.70f);
                break;
            case '5':
                m = h * 0.40f; ry = Math.min(w * 0.60f, (h - m) / 2);
                p.moveTo(w * 0.95f, 0); p.lineTo(w * 0.09f, 0); p.lineTo(0, m + ry * 0.80f);
                q = new Path();
                q.moveTo(0, m + ry * 0.80f);
                q.cubicTo(w * 0.06f, m + ry * 0.25f, w * 0.26f, m, w * 0.5f, m);
                q.arcTo(oval(0, m, w, m + 2 * ry), 270, 90, false);
                q.lineTo(w, h - ry);
                q.arcTo(oval(0, h - 2 * ry, w, h), 0, 180, false);
                break;
            case '6':
            case '9':
                m = h * 0.40f;
                float r2 = Math.min(w * 0.60f, (h - m) / 2);
                p.arcTo(oval(0, 0, w, 2 * ry), 0, -180, true);
                p.lineTo(0, h - r2);
                q = new Path();
                q.addRoundRect(oval(0, m, w, h), w / 2, r2, Path.Direction.CW);
                if (c == '9') {
                    Matrix t = new Matrix();
                    t.setRotate(180, w / 2, h / 2);
                    p.transform(t); q.transform(t);
                }
                break;
            case '7':
                p.moveTo(-w * 0.2f, 0); p.lineTo(w, 0);
                p.cubicTo(w * 0.62f, h * 0.36f, w * 0.34f, h * 0.62f, w * 0.27f, h * 1.05f);
                break;
            case '8':
                m = h * 0.465f;
                p.addRoundRect(oval(w * 0.04f, 0, w * 0.96f, m), w * 0.46f, Math.min(w * 0.60f, m / 2), Path.Direction.CW);
                q = new Path();
                q.addRoundRect(oval(0, m, w, h), w / 2, Math.min(w * 0.60f, (h - m) / 2), Path.Direction.CW);
                break;
        }
        return q == null ? new Path[]{p} : new Path[]{p, q};
    }

    static void paint(Canvas c, Path path, float h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xF8FFFFFF, 0xE2F4F7FB, 0xCCE3E9F0}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        p.setShader(new LinearGradient(-300, 0, 300, h, new int[]{0xFFFFFFFF, 0x50FFFFFF, 0xE6FFFFFF}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        c.drawPath(path, p);
        c.restore();
    }

    /** Prueba sin tocar la interfaz: app_process / com.esteban.relojiphone.Digits salida.png */
    public static void main(String[] a) throws Exception {
        Bitmap b = Bitmap.createBitmap(3000, 2200, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        String[] t = {"12:34", "05:67", "4:58", "10:29"};
        for (int i = 0; i < 3; i++) { c.save(); c.translate(500 + i * 1000, 20); paint(c, font(t[i], 860), 860); c.restore(); }
        c.save(); c.translate(500, 920); paint(c, font(t[3], 860), 860); c.restore();
        c.save(); c.translate(1500, 920); paint(c, font("8:36", 550), 550); c.restore();
        c.save(); c.translate(2500, 920); paint(c, font("4:58", 252), 252); c.restore();
        c.save(); c.translate(2500, 1220); paint(c, classic("4:58", 252), 252); c.restore();
        c.save(); c.translate(1500, 1520); paint(c, font("12:34", 205), 205); c.restore();
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(a[0])) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        System.exit(0);
    }
}
