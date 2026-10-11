package io.github.tournique80.wifiguardian;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Componentes gráficos dibujados a mano (sin librerías): pulso de estado, medidor y gráfico de temperatura. */
final class Graficos {
    private Graficos() {}

    static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    static Typeface fuente(boolean negrita) {
        Typeface t = Typeface.create(negrita ? "google-sans-medium" : "google-sans", Typeface.NORMAL);
        if (t == null || t.equals(Typeface.DEFAULT)) t = Typeface.create(negrita ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL);
        return t;
    }

    static int conAlfa(int color, int alfa) {
        return Color.argb(alfa, Color.red(color), Color.green(color), Color.blue(color));
    }

    // ------------------------------------------------------------------ Pulso

    /** Escudo dentro de un círculo, con ondas que se expanden mientras la protección está activa. */
    static final class Pulso extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Drawable icono;
        private final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        private int color = Color.GRAY, colorIcono = Color.WHITE;
        private boolean activo;
        private float fase;

        Pulso(Context c) {
            super(c);
            icono = c.getDrawable(R.drawable.ic_stat).mutate();
            anim.setDuration(2400);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                fase = (float) a.getAnimatedValue();
                invalidate();
            });
        }

        void set(int color, int colorIcono, boolean activo) {
            this.color = color;
            this.colorIcono = colorIcono;
            if (activo != this.activo) {
                this.activo = activo;
                if (activo && isAttachedToWindow()) anim.start();
                else if (!activo) anim.cancel();
            }
            invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (activo) anim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            anim.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float rMax = Math.min(cx, cy);
            float r = rMax * 0.62f;
            p.setStyle(Paint.Style.FILL);
            if (activo) {
                for (int k = 0; k < 2; k++) {
                    float f = (fase + k * 0.5f) % 1f;
                    p.setColor(conAlfa(color, (int) (110 * (1 - f))));
                    c.drawCircle(cx, cy, r + f * (rMax - r), p);
                }
            }
            p.setColor(color);
            c.drawCircle(cx, cy, r, p);
            int lado = (int) (r * 1.05f);
            icono.setTint(colorIcono);
            icono.setBounds((int) (cx - lado / 2f), (int) (cy - lado / 2f), (int) (cx + lado / 2f), (int) (cy + lado / 2f));
            icono.draw(c);
        }
    }

    // ------------------------------------------------------------------ Medidor

    /** Medidor circular de 270° con zonas segura / precaución / riesgo y el valor actual al centro. */
    static final class Medidor extends View {
        static final float MIN = 15f, MAX = 45f;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arco = new RectF();
        private double temp = Double.NaN;
        private float uReinicio = 28f, uRiesgo = 30f;
        private float animado = Float.NaN;
        private int cPista, cTexto, cTextoSec, cVerde, cAmbar, cRojo;
        private String etiqueta = "";
        private ValueAnimator anim;

        Medidor(Context c) {
            super(c);
        }

        void colores(int pista, int texto, int textoSec, int verde, int ambar, int rojo) {
            cPista = pista; cTexto = texto; cTextoSec = textoSec; cVerde = verde; cAmbar = ambar; cRojo = rojo;
        }

        void set(double t, float reinicio, float riesgo, String etiquetaZona) {
            uReinicio = reinicio;
            uRiesgo = riesgo;
            etiqueta = etiquetaZona;
            if (Double.isNaN(t)) {
                temp = t;
                invalidate();
                return;
            }
            float desde = Float.isNaN(animado) ? (float) MIN : animado;
            if (Double.isNaN(temp) || Math.abs(t - temp) > 0.05) {
                temp = t;
                if (anim != null) anim.cancel();
                anim = ValueAnimator.ofFloat(desde, (float) t);
                anim.setDuration(900);
                anim.addUpdateListener(a -> {
                    animado = (float) a.getAnimatedValue();
                    invalidate();
                });
                anim.start();
            }
        }

        private float angulo(float g) {
            float f = (Math.max(MIN, Math.min(MAX, g)) - MIN) / (MAX - MIN);
            return 135f + f * 270f;
        }

        @Override
        protected void onDraw(Canvas c) {
            Context ctx = getContext();
            float w = getWidth(), h = getHeight();
            float grosor = dp(ctx, 12);
            float lado = Math.min(w, h * 1.12f) - grosor * 2;
            float cx = w / 2f, cy = h / 2f + dp(ctx, 8);
            arco.set(cx - lado / 2, cy - lado / 2, cx + lado / 2, cy + lado / 2);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(grosor);
            p.setColor(cPista);
            c.drawArc(arco, 135, 270, false, p);

            // zonas, finas, por fuera
            p.setStrokeWidth(dp(ctx, 3));
            p.setStrokeCap(Paint.Cap.BUTT);
            RectF ext = new RectF(arco);
            float sep = grosor / 2 + dp(ctx, 5);
            ext.inset(-sep, -sep);
            float a0 = angulo(MIN), a1 = angulo(uReinicio), a2 = angulo(uRiesgo), a3 = angulo(MAX);
            p.setColor(conAlfa(cVerde, 170));
            c.drawArc(ext, a0, a1 - a0, false, p);
            p.setColor(conAlfa(cAmbar, 200));
            c.drawArc(ext, a1, a2 - a1, false, p);
            p.setColor(conAlfa(cRojo, 200));
            c.drawArc(ext, a2, a3 - a2, false, p);

            float v = Float.isNaN(animado) ? (Double.isNaN(temp) ? Float.NaN : (float) temp) : animado;
            int cZona = Float.isNaN(v) ? cTextoSec : v >= uRiesgo ? cRojo : v > uReinicio ? cAmbar : cVerde;
            if (!Float.isNaN(v)) {
                p.setStrokeWidth(grosor);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(cZona);
                c.drawArc(arco, 135, angulo(v) - 135, false, p);
                // punta
                double rad = Math.toRadians(angulo(v));
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.WHITE);
                c.drawCircle(cx + (float) (Math.cos(rad) * lado / 2), cy + (float) (Math.sin(rad) * lado / 2), grosor * 0.28f, p);
            }

            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(fuente(true));
            p.setColor(cTexto);
            p.setTextSize(lado * 0.24f);
            String valor = Float.isNaN(v) ? "—" : String.format(Locale.getDefault(), "%.1f°", Registro.enUnidad(ctx, v));
            c.drawText(valor, cx, cy + lado * 0.07f, p);
            p.setTypeface(fuente(false));
            p.setTextSize(lado * 0.085f);
            p.setColor(cTextoSec);
            c.drawText(Registro.fahrenheit(ctx) ? "°F" : "°C", cx, cy + lado * 0.2f, p);
            p.setTypeface(fuente(true));
            p.setColor(cZona);
            p.setTextSize(lado * 0.09f);
            c.drawText(etiqueta, cx, cy + lado * 0.45f, p);
        }
    }

    // ------------------------------------------------------------------ Gráfico

    /** Línea de temperatura de las últimas horas, con bandas de riesgo y las caídas marcadas en rojo. */
    static final class Grafico extends View {
        static final long VENTANA_MS = 12L * 3600 * 1000;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<long[]> puntos = new ArrayList<>(); // {ms, temp*10}
        private final List<long[]> caidas = new ArrayList<>(); // {ms, temp*10}
        private float uReinicio = 28f, uRiesgo = 30f;
        private int cLinea, cTexto, cTextoSec, cRejilla, cAmbar, cRojo;
        private String vacio = "";
        private float revelado = 1f;

        Grafico(Context c) {
            super(c);
        }

        void colores(int linea, int texto, int textoSec, int rejilla, int ambar, int rojo) {
            cLinea = linea; cTexto = texto; cTextoSec = textoSec; cRejilla = rejilla; cAmbar = ambar; cRojo = rojo;
        }

        void set(List<long[]> pts, List<long[]> drops, float reinicio, float riesgo, String textoVacio) {
            boolean primera = puntos.isEmpty() && !pts.isEmpty();
            puntos.clear();
            puntos.addAll(pts);
            caidas.clear();
            caidas.addAll(drops);
            uReinicio = reinicio;
            uRiesgo = riesgo;
            vacio = textoVacio;
            if (primera) {
                ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
                a.setDuration(1100);
                a.addUpdateListener(x -> {
                    revelado = (float) x.getAnimatedValue();
                    invalidate();
                });
                a.start();
            } else {
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            Context ctx = getContext();
            float w = getWidth(), h = getHeight();
            float izq = dp(ctx, 34), der = dp(ctx, 6), arr = dp(ctx, 8), abj = dp(ctx, 22);
            float gw = w - izq - der, gh = h - arr - abj;
            long ahora = System.currentTimeMillis(), desde = ahora - VENTANA_MS;

            float tMin = 18f, tMax = 38f;
            for (long[] q : puntos) {
                tMin = Math.min(tMin, q[1] / 10f - 1);
                tMax = Math.max(tMax, q[1] / 10f + 1);
            }
            final float fMin = tMin, fMax = tMax;
            java.util.function.DoubleUnaryOperator yDe = t -> arr + gh * (1 - (t - fMin) / (fMax - fMin));

            // bandas de zona
            p.setStyle(Paint.Style.FILL);
            p.setColor(conAlfa(cRojo, 26));
            c.drawRect(izq, arr, izq + gw, (float) yDe.applyAsDouble(uRiesgo), p);
            p.setColor(conAlfa(cAmbar, 30));
            c.drawRect(izq, (float) yDe.applyAsDouble(uRiesgo), izq + gw, (float) yDe.applyAsDouble(uReinicio), p);

            // rejilla y etiquetas Y (en la unidad elegida)
            p.setTypeface(fuente(false));
            p.setTextSize(dp(ctx, 10));
            p.setTextAlign(Paint.Align.RIGHT);
            for (float g = (float) Math.ceil(fMin / 5) * 5; g <= fMax; g += 5) {
                float y = (float) yDe.applyAsDouble(g);
                p.setColor(cRejilla);
                p.setStrokeWidth(dp(ctx, 1));
                c.drawLine(izq, y, izq + gw, y, p);
                p.setColor(cTextoSec);
                c.drawText(Math.round(Registro.enUnidad(ctx, g)) + "°", izq - dp(ctx, 6), y + dp(ctx, 3.5f), p);
            }

            // etiquetas X
            SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
            p.setTextAlign(Paint.Align.CENTER);
            for (int k = 0; k <= 4; k++) {
                long t = desde + k * VENTANA_MS / 4;
                float x = izq + gw * k / 4f;
                p.setColor(cTextoSec);
                p.setTextAlign(k == 0 ? Paint.Align.LEFT : k == 4 ? Paint.Align.RIGHT : Paint.Align.CENTER);
                c.drawText(hm.format(new Date(t)), x, h - dp(ctx, 5), p);
            }

            if (puntos.size() < 2) {
                p.setTextAlign(Paint.Align.CENTER);
                p.setColor(cTextoSec);
                p.setTextSize(dp(ctx, 13));
                c.drawText(vacio, izq + gw / 2, arr + gh / 2, p);
                return;
            }

            // línea suavizada + relleno con degradado
            Path linea = new Path();
            float limite = izq + gw * revelado;
            float px = 0, py = 0;
            boolean inicio = true;
            for (long[] q : puntos) {
                float x = izq + gw * (q[0] - desde) / (float) VENTANA_MS;
                if (x > limite) break;
                float y = (float) yDe.applyAsDouble(q[1] / 10f);
                if (inicio) {
                    linea.moveTo(x, y);
                    inicio = false;
                } else {
                    float mx = (px + x) / 2;
                    linea.cubicTo(mx, py, mx, y, x, y);
                }
                px = x;
                py = y;
            }
            Path relleno = new Path(linea);
            relleno.lineTo(px, arr + gh);
            float x0 = izq + gw * (puntos.get(0)[0] - desde) / (float) VENTANA_MS;
            relleno.lineTo(x0, arr + gh);
            relleno.close();
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, arr, 0, arr + gh, conAlfa(cLinea, 90), conAlfa(cLinea, 0), Shader.TileMode.CLAMP));
            c.drawPath(relleno, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(ctx, 2.5f));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(cLinea);
            c.drawPath(linea, p);

            // caídas
            p.setStyle(Paint.Style.FILL);
            for (long[] q : caidas) {
                float x = izq + gw * (q[0] - desde) / (float) VENTANA_MS;
                if (x < izq || x > limite) continue;
                float y = (float) yDe.applyAsDouble(q[1] / 10f);
                p.setColor(conAlfa(cRojo, 60));
                c.drawCircle(x, y, dp(ctx, 9), p);
                p.setColor(cRojo);
                c.drawCircle(x, y, dp(ctx, 4.5f), p);
            }
            // último punto
            p.setColor(cLinea);
            c.drawCircle(px, py, dp(ctx, 4), p);
        }
    }
}
