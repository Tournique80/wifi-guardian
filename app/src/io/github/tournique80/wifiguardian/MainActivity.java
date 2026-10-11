package io.github.tournique80.wifiguardian;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Pantalla principal (Material You, sin librerías): estado en vivo, medidor, gráfico, ajustes y actividad. */
public class MainActivity extends Activity {

    // ---------------------------------------------------------------- paleta

    private boolean oscuro;
    private int cFondo, cTarjeta, cTexto, cTextoSec, cAcento, cBorde, cPista;

    private static final int VERDE = 0, AMBAR = 1, ROJO = 2, AZUL = 3, GRIS = 4;

    private int contenedor(int tono) {
        switch (tono) {
            case VERDE: return oscuro ? 0xFF1E4D2B : 0xFFC4EED0;
            case AMBAR: return oscuro ? 0xFF4A3B00 : 0xFFFFE08D;
            case ROJO:  return oscuro ? 0xFF5C1411 : 0xFFFFDAD6;
            case AZUL:  return getColor(oscuro ? android.R.color.system_accent1_800 : android.R.color.system_accent1_100);
            default:    return getColor(oscuro ? android.R.color.system_neutral2_800 : android.R.color.system_neutral2_100);
        }
    }

    private int sobreContenedor(int tono) {
        switch (tono) {
            case VERDE: return oscuro ? 0xFFC4EED0 : 0xFF0F5223;
            case AMBAR: return oscuro ? 0xFFFFE08D : 0xFF574500;
            case ROJO:  return oscuro ? 0xFFFFDAD6 : 0xFF8C1D18;
            case AZUL:  return getColor(oscuro ? android.R.color.system_accent1_100 : android.R.color.system_accent1_900);
            default:    return cTexto;
        }
    }

    private int punto(int tono) {
        switch (tono) {
            case VERDE: return 0xFF34A853;
            case AMBAR: return 0xFFF9AB00;
            case ROJO:  return 0xFFEA4335;
            case AZUL:  return cAcento;
            default:    return cTextoSec;
        }
    }

    // ---------------------------------------------------------------- vistas

    private LinearLayout col;
    private LinearLayout heroe;
    private Graficos.Pulso pulso;
    private TextView heroeTitulo, heroeTexto, heroeVivo;
    private LinearLayout tarjSetup, filasSetup;
    private Graficos.Medidor medidor;
    private TextView valDesde, subDesde, valCaidas, subCaidas, valPaquetes;
    private Graficos.Grafico grafico;
    private TextView consejoTemp;
    private Switch swActiva, swPantalla, swSinRed;
    private TextView valorUnidad, valorLimites;
    private LinearLayout listaEventos;
    private TextView pie;

    private long ultimosEnviados = -1, ultimoMs;
    private int pps;
    private long ultimoGraficoMs;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresco = new Runnable() {
        @Override
        public void run() {
            refrescar();
            handler.postDelayed(this, 2000);
        }
    };

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) getActionBar().hide();

        oscuro = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        cFondo = getColor(oscuro ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_50);
        cTarjeta = getColor(oscuro ? android.R.color.system_neutral1_800 : android.R.color.system_neutral1_10);
        cTexto = getColor(oscuro ? android.R.color.system_neutral1_50 : android.R.color.system_neutral1_900);
        cTextoSec = getColor(oscuro ? android.R.color.system_neutral2_200 : android.R.color.system_neutral2_700);
        cAcento = getColor(oscuro ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
        cBorde = getColor(oscuro ? android.R.color.system_neutral2_700 : android.R.color.system_neutral2_200);
        cPista = getColor(oscuro ? android.R.color.system_neutral2_700 : android.R.color.system_neutral2_100);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (!oscuro && getWindow().getInsetsController() != null) {
            int claros = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(claros, claros);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cFondo);
        scroll.setFillViewport(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(col);
        final int lado = dp(16);
        // El contenido se recorta bajo la barra de estado en vez de pasar por debajo de la hora y los íconos.
        scroll.setClipToPadding(true);
        scroll.setOnApplyWindowInsetsListener((v, ins) -> {
            android.graphics.Insets s = ins.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(0, s.top, 0, 0);
            col.setPadding(lado, dp(10), lado, s.bottom + dp(28));
            return ins;
        });

        construirEncabezado();
        construirSetup();
        construirHeroe();
        construirIndicadores();
        construirGrafico();
        construirAjustes();
        construirActividad();
        pie = texto("", 12, cTextoSec, false);
        pie.setGravity(Gravity.CENTER);
        pie.setPadding(0, dp(8), 0, 0);
        pie.setLineSpacing(0, 1.2f);
        col.addView(pie);

        setContentView(scroll);
        conectarInterruptores();

        if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        if (swActiva.isChecked() && !GuardService.corriendo) GuardService.iniciar(this);
        animarEntrada();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ultimoGraficoMs = 0;
        handler.post(refresco);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresco);
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        refrescar();
    }

    // ---------------------------------------------------------------- construcción

    private void construirEncabezado() {
        LinearLayout cab = new LinearLayout(this);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView titulo = texto(getString(R.string.app_name), 28, cTexto, true);
        t.addView(titulo);
        t.addView(texto(getString(R.string.subtitle, android.os.Build.MODEL), 14, cTextoSec, false));
        cab.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView info = texto("ⓘ", 22, cAcento, true);
        info.setGravity(Gravity.CENTER);
        info.setContentDescription(getString(R.string.about));
        info.setBackground(ondulacion(Color.TRANSPARENT, dp(24)));
        info.setOnClickListener(v -> mostrarAcerca());
        cab.addView(info, new LinearLayout.LayoutParams(dp(48), dp(48)));
        cab.setPadding(dp(4), dp(8), 0, dp(16));
        col.addView(cab);
    }

    private void construirSetup() {
        tarjSetup = tarjeta();
        tarjSetup.setBackground(fondo(contenedor(AZUL), dp(28)));
        tarjSetup.addView(texto(getString(R.string.setup_title), 17, sobreContenedor(AZUL), true));
        TextView s = texto(getString(R.string.setup_sub), 13, sobreContenedor(AZUL), false);
        s.setPadding(0, dp(2), 0, dp(4));
        tarjSetup.addView(s);
        filasSetup = new LinearLayout(this);
        filasSetup.setOrientation(LinearLayout.VERTICAL);
        tarjSetup.addView(filasSetup);
        col.addView(tarjSetup, margenAbajo(dp(12)));
    }

    private void construirHeroe() {
        heroe = new LinearLayout(this);
        heroe.setGravity(Gravity.CENTER_VERTICAL);
        heroe.setPadding(dp(14), dp(18), dp(20), dp(18));
        pulso = new Graficos.Pulso(this);
        heroe.addView(pulso, new LinearLayout.LayoutParams(dp(92), dp(92)));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(12), 0, 0, 0);
        heroeTitulo = texto("", 22, cTexto, true);
        heroeTexto = texto("", 14, cTexto, false);
        heroeTexto.setPadding(0, dp(3), 0, dp(8));
        heroeVivo = texto("", 12, cTexto, true);
        heroeVivo.setPadding(dp(10), dp(4), dp(10), dp(4));
        tx.addView(heroeTitulo);
        tx.addView(heroeTexto);
        LinearLayout envVivo = new LinearLayout(this);
        envVivo.addView(heroeVivo);
        tx.addView(envVivo);
        heroe.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(heroe, margenAbajo(dp(12)));
    }

    private void construirIndicadores() {
        LinearLayout fila = new LinearLayout(this);
        // medidor grande
        LinearLayout tMed = tarjeta();
        tMed.setPadding(dp(8), dp(14), dp(8), dp(8));
        TextView et = texto(getString(R.string.t_temp), 13, cTextoSec, false);
        et.setGravity(Gravity.CENTER);
        tMed.addView(et);
        medidor = new Graficos.Medidor(this);
        medidor.colores(cPista, cTexto, cTextoSec, punto(VERDE), punto(AMBAR), punto(ROJO));
        medidor.setOnClickListener(v -> editarUmbrales());
        tMed.addView(medidor, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        LinearLayout.LayoutParams lpMed = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.15f);
        lpMed.rightMargin = dp(10);
        fila.addView(tMed, lpMed);

        // dos indicadores apilados
        LinearLayout pila = new LinearLayout(this);
        pila.setOrientation(LinearLayout.VERTICAL);
        LinearLayout kDesde = indicador(getString(R.string.k_since));
        valDesde = (TextView) kDesde.getChildAt(1);
        subDesde = (TextView) kDesde.getChildAt(2);
        LinearLayout kCaidas = indicador(getString(R.string.k_drops24));
        valCaidas = (TextView) kCaidas.getChildAt(1);
        subCaidas = (TextView) kCaidas.getChildAt(2);
        pila.addView(kDesde, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        View sep = new View(this);
        pila.addView(sep, new LinearLayout.LayoutParams(1, dp(10)));
        pila.addView(kCaidas, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        fila.addView(pila, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        col.addView(fila, margenAbajo(dp(12)));
    }

    private void construirGrafico() {
        LinearLayout t = tarjeta();
        LinearLayout cab = new LinearLayout(this);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        cab.addView(texto(getString(R.string.chart_title), 16, cTexto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout kp = new LinearLayout(this);
        kp.setOrientation(LinearLayout.VERTICAL);
        kp.setGravity(Gravity.END);
        valPaquetes = texto("—", 15, cTexto, true);
        kp.addView(valPaquetes);
        kp.addView(texto(getString(R.string.k_packets), 11, cTextoSec, false));
        cab.addView(kp);
        t.addView(cab);
        grafico = new Graficos.Grafico(this);
        grafico.colores(cAcento, cTexto, cTextoSec, cBorde, punto(AMBAR), punto(ROJO));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(180));
        lp.topMargin = dp(12);
        t.addView(grafico, lp);
        TextView ley = texto(getString(R.string.chart_legend), 11, cTextoSec, false);
        ley.setPadding(0, dp(6), 0, 0);
        t.addView(ley);
        consejoTemp = texto("", 13, cTextoSec, false);
        consejoTemp.setPadding(0, dp(10), 0, 0);
        consejoTemp.setLineSpacing(0, 1.1f);
        t.addView(consejoTemp);
        col.addView(t, margenAbajo(dp(12)));
    }

    private void construirAjustes() {
        LinearLayout t = tarjeta();
        t.addView(texto(getString(R.string.s_title), 16, cTexto, true));
        swActiva = interruptor(t, getString(R.string.s_active), getString(R.string.s_active_sub));
        swPantalla = interruptor(t, getString(R.string.s_screen), getString(R.string.s_screen_sub));
        swSinRed = interruptor(t, getString(R.string.s_nonet), getString(R.string.s_nonet_sub));
        valorUnidad = filaValor(t, getString(R.string.s_unit), v -> elegirUnidad());
        valorLimites = filaValor(t, getString(R.string.th_title), v -> editarUmbrales());
        col.addView(t, margenAbajo(dp(12)));
    }

    private void construirActividad() {
        LinearLayout t = tarjeta();
        t.addView(texto(getString(R.string.a_title), 16, cTexto, true));
        listaEventos = new LinearLayout(this);
        listaEventos.setOrientation(LinearLayout.VERTICAL);
        listaEventos.setPadding(0, dp(4), 0, 0);
        t.addView(listaEventos);
        col.addView(t, margenAbajo(dp(12)));
    }

    private void conectarInterruptores() {
        swActiva.setChecked(GuardService.prefs(this).getBoolean(GuardService.PREF_ACTIVA, true));
        swPantalla.setChecked(GuardService.prefs(this).getBoolean(GuardService.PREF_PANTALLA_APAGADA, true));
        swSinRed.setChecked(GuardService.prefs(this).getBoolean(GuardService.PREF_SIN_RED, false));
        swActiva.setOnCheckedChangeListener((v, on) -> {
            if (on) GuardService.iniciar(this);
            else GuardService.detener(this);
            handler.postDelayed(this::refrescar, 300);
        });
        swPantalla.setOnCheckedChangeListener((v, on) -> {
            GuardService.prefs(this).edit().putBoolean(GuardService.PREF_PANTALLA_APAGADA, on).apply();
            Registro.evento(this, "AJUSTE", "pantalla_apagada=" + on);
        });
        swSinRed.setOnCheckedChangeListener((v, on) -> {
            GuardService.prefs(this).edit().putBoolean(GuardService.PREF_SIN_RED, on).apply();
            Registro.evento(this, "AJUSTE", "sin_red=" + on);
            if (on && !GuardService.permisoSinRed(this)) {
                requestPermissions(new String[]{"android.permission.NEARBY_WIFI_DEVICES"}, 2);
            }
            refrescar();
        });
    }

    private void animarEntrada() {
        for (int i = 0; i < col.getChildCount(); i++) {
            View v = col.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(dp(24));
            v.animate().alpha(1f).translationY(0).setStartDelay(60L * i).setDuration(420)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }

    // ---------------------------------------------------------------- refresco

    private void refrescar() {
        boolean corriendo = GuardService.corriendo;
        boolean wifi = GuardService.wifiConectado;
        boolean ap = GuardService.apActivo;
        boolean esperando = GuardService.prefs(this).getBoolean(GuardService.PREF_ESPERANDO_ENFRIAR, false);
        boolean pantallaApagadaOk = GuardService.prefs(this).getBoolean(GuardService.PREF_PANTALLA_APAGADA, true);
        boolean sinRed = GuardService.prefs(this).getBoolean(GuardService.PREF_SIN_RED, false);
        int caidasTotal = GuardService.prefs(this).getInt(GuardService.PREF_CAIDAS, 0);
        double t = Registro.temperaturaNum(this);
        double uRe = GuardService.umbralReinicio(this), uRi = GuardService.umbralRiesgo(this);
        boolean caliente = !Double.isNaN(t) && t >= uRi;

        // paquetes por segundo
        long ahora = System.currentTimeMillis();
        long env = GuardService.enviados;
        if (ultimosEnviados >= 0 && ahora > ultimoMs) {
            pps = (int) Math.round((env - ultimosEnviados) * 1000.0 / (ahora - ultimoMs));
        }
        ultimosEnviados = env;
        ultimoMs = ahora;

        // --- estado principal
        int tono;
        String tit, txt;
        boolean latiendo = false;
        if (!corriendo) {
            tono = GRIS; tit = getString(R.string.h_stopped); txt = getString(R.string.h_stopped_txt);
        } else if (esperando) {
            tono = ROJO; tit = getString(R.string.h_down);
            txt = !Double.isNaN(t) && t <= uRe ? getString(R.string.h_down_cool) : getString(R.string.h_down_hot, Registro.mostrar(this, uRe));
        } else if (!wifi && ap) {
            tono = VERDE; tit = getString(R.string.h_ap); txt = getString(R.string.h_ap_txt, GuardService.apInterfaz);
            latiendo = true;
        } else if (!wifi) {
            tono = AZUL; tit = getString(R.string.h_no_wifi);
            txt = sinRed && !GuardService.permisoSinRed(this) ? getString(R.string.s_nonet_denied) : getString(R.string.h_no_wifi_txt);
        } else if (caliente) {
            tono = AMBAR; tit = getString(R.string.h_hot); txt = getString(R.string.h_hot_txt, Registro.mostrar(this, uRi));
            latiendo = true;
        } else {
            tono = VERDE; tit = getString(R.string.h_ok);
            txt = getString(R.string.h_ok_txt, GuardService.puerta);
            if (pantallaApagadaOk) txt = getString(R.string.h_ok_screen_off, txt);
            latiendo = true;
        }
        heroe.setBackground(fondo(contenedor(tono), dp(32)));
        int sobre = sobreContenedor(tono);
        heroeTitulo.setTextColor(sobre);
        heroeTexto.setTextColor(sobre);
        heroeTitulo.setText(tit);
        heroeTexto.setText(txt);
        pulso.set(punto(tono), Color.WHITE, latiendo && pps > 0);
        heroeVivo.setText(latiendo && pps > 0 ? "● " + getString(R.string.live_pps, pps) : "○ " + getString(R.string.live_idle));
        heroeVivo.setTextColor(sobre);
        heroeVivo.setBackground(fondo(Graficos.conAlfa(sobre, 28), dp(20)));

        // --- configuración pendiente
        refrescarSetup(sinRed);

        // --- medidor
        int tonoT = Double.isNaN(t) ? GRIS : t >= uRi ? ROJO : t > uRe ? AMBAR : VERDE;
        String zona = tonoT == ROJO ? getString(R.string.z_risk) : tonoT == AMBAR ? getString(R.string.z_caution)
                : tonoT == VERDE ? getString(R.string.z_safe) : "";
        medidor.set(t, (float) uRe, (float) uRi, zona);

        // --- indicadores e historial (el gráfico se recalcula cada 30 s)
        valPaquetes.setText(compacto(env));
        if (ahora - ultimoGraficoMs > 30_000) {
            ultimoGraficoMs = ahora;
            List<Object[]> ev = Registro.desde(this, ahora - Graficos.Grafico.VENTANA_MS - 3600_000L);
            List<long[]> pts = new ArrayList<>(), drops = new ArrayList<>();
            int caidas24 = 0;
            long ultimaCaida = -1, primerEvento = ev.isEmpty() ? ahora : (Long) ev.get(0)[0];
            List<Object[]> ev24 = Registro.desde(this, ahora - 24 * 3600_000L);
            for (Object[] e : ev24) if ("CAIDA_CHIP_WIFI".equals(e[1])) caidas24++;
            for (Object[] e : ev) {
                long ms = (Long) e[0], tt = (Long) e[3];
                if ("CAIDA_CHIP_WIFI".equals(e[1])) ultimaCaida = ms;
                if (tt == Long.MIN_VALUE || ms < ahora - Graficos.Grafico.VENTANA_MS) continue;
                if ("CAIDA_CHIP_WIFI".equals(e[1])) drops.add(new long[]{ms, tt});
                if (pts.isEmpty() || ms - pts.get(pts.size() - 1)[0] > 60_000) pts.add(new long[]{ms, tt});
            }
            if (!Double.isNaN(t)) pts.add(new long[]{ahora, Math.round(t * 10)});
            grafico.set(pts, drops, (float) uRe, (float) uRi, getString(R.string.chart_empty));

            String ultima = GuardService.prefs(this).getString(GuardService.PREF_ULTIMA_CAIDA, null);
            long refMs = ultimaCaida > 0 ? ultimaCaida : parsearFecha(ultima, primerEvento);
            valDesde.setText(duracion(ahora - refMs));
            subDesde.setText(ultimaCaida > 0 || ultima != null ? "" : getString(R.string.k_since_never));
            valCaidas.setText(String.valueOf(caidas24));
            valCaidas.setTextColor(caidas24 > 0 ? punto(ROJO) : punto(VERDE));
            subCaidas.setText(getString(R.string.k_total, caidasTotal));
        }

        consejoTemp.setText(getString(R.string.temp_hint) + (Registro.cargando(this) ? " " + getString(R.string.temp_charging) : ""));

        // --- ajustes
        String u = GuardService.prefs(this).getString(Registro.PREF_UNIDAD, "");
        valorUnidad.setText(u.equals("C") ? getString(R.string.unit_c) : u.equals("F") ? getString(R.string.unit_f)
                : getString(R.string.unit_auto, Registro.fahrenheit(this) ? "°F" : "°C"));
        valorLimites.setText(getString(R.string.s_limits_val, Registro.mostrar(this, uRe), Registro.mostrar(this, uRi)));

        // --- actividad, agrupada por día
        listaEventos.removeAllViews();
        List<String> ult = Registro.ultimas(this, 250);
        Collections.reverse(ult);
        int mostrados = 0;
        String diaActual = null;
        for (String l : ult) {
            String[] p = l.split(";", -1);
            if (p.length < 2 || p[0].length() < 16) continue;
            String[] evt = traducir(p[1], p.length > 2 ? p[2] : "");
            if (evt == null || p[1].equals("TEMP")) continue; // la temperatura ya se ve en el gráfico
            String dia = p[0].substring(0, 10);
            if (!dia.equals(diaActual)) {
                diaActual = dia;
                TextView cabDia = texto(nombreDia(dia), 12, cAcento, true);
                cabDia.setPadding(0, dp(mostrados == 0 ? 8 : 16), 0, dp(2));
                listaEventos.addView(cabDia);
            }
            listaEventos.addView(filaEvento(Integer.parseInt(evt[0]), evt[3], evt[1], evt[2], p[0].substring(11, 16)));
            if (++mostrados >= 30) break;
        }
        if (mostrados == 0) listaEventos.addView(texto(getString(R.string.a_empty), 14, cTextoSec, false));

        boolean detalle = checkSelfPermission("android.permission.READ_LOGS") == PackageManager.PERMISSION_GRANTED;
        String version = "";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        pie.setText(getString(detalle ? R.string.f_logs_on : R.string.f_logs_off) + "\n"
                + getString(R.string.f_version, version) + "  ·  🇨🇱 by Totihue");
    }

    private void refrescarSetup(boolean sinRed) {
        filasSetup.removeAllViews();
        boolean notif = checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        boolean bat = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        boolean cerca = !sinRed || GuardService.permisoSinRed(this);
        if (!notif) filaSetup(R.string.setup_notif, R.string.setup_notif_sub,
                v -> requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1));
        if (!bat) filaSetup(R.string.setup_bat, R.string.setup_bat_sub,
                v -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));
        if (!cerca) filaSetup(R.string.setup_near, R.string.setup_near_sub,
                v -> requestPermissions(new String[]{"android.permission.NEARBY_WIFI_DEVICES"}, 2));
        tarjSetup.setVisibility(notif && bat && cerca ? View.GONE : View.VISIBLE);
    }

    private void filaSetup(int titulo, int detalle, View.OnClickListener accion) {
        int c = sobreContenedor(AZUL);
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(10), 0, 0);
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(texto(getString(titulo), 15, c, true));
        tx.addView(texto(getString(detalle), 12, c, false));
        f.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button b = new Button(this);
        b.setText(R.string.setup_allow);
        b.setAllCaps(false);
        b.setTextColor(contenedor(AZUL));
        b.setBackground(ondulacion(c, dp(20)));
        b.setPadding(dp(18), 0, dp(18), 0);
        b.setMinHeight(dp(40));
        b.setMinimumHeight(dp(40));
        b.setOnClickListener(accion);
        f.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        filasSetup.addView(f);
    }

    /** {tono, título, detalle, símbolo} en lenguaje simple, o null para ocultar el evento. */
    private String[] traducir(String ev, String det) {
        switch (ev) {
            case "CAIDA_CHIP_WIFI": {
                int m = det.startsWith("no_arranco") ? R.string.e_drop_boot
                        : det.startsWith("recuperacion") ? R.string.e_drop_recovery : R.string.e_drop_off;
                return new String[]{"" + ROJO, getString(R.string.e_drop), getString(m), "!"};
            }
            case "WIFI_RECUPERADO":
            case "WIFI_SE_RECUPERO":    return new String[]{"" + VERDE, getString(R.string.e_recovered), "", "✓"};
            case "AVISO_YA_FRIO":       return new String[]{"" + AZUL, getString(R.string.e_ready),
                    getString(R.string.e_ready_sub, Registro.mostrar(this, parsearGrados(det))), "❄"};
            case "WIFI_CONECTADO":      return new String[]{"" + VERDE, getString(R.string.e_connected), "", "✓"};
            case "WIFI_DESCONECTADO":   return new String[]{"" + GRIS, getString(R.string.e_disconnected), getString(R.string.e_disconnected_sub), "–"};
            case "WIFI_APAGADO_POR_USUARIO": return new String[]{"" + GRIS, getString(R.string.e_user_off), "", "○"};
            case "SERVICIO_INICIADO":   return new String[]{"" + AZUL, getString(R.string.e_started), "", "▶"};
            case "SERVICIO_DETENIDO":   return new String[]{"" + GRIS, getString(R.string.e_stopped), "", "■"};
            case "ARRANQUE_TELEFONO":
                return det.contains("BOOT") ? new String[]{"" + AZUL, getString(R.string.e_boot), "", "↑"}
                        : new String[]{"" + AZUL, getString(R.string.e_updated), "", "↻"};
            case "TEMP": {
                double v = parsearGrados(det);
                double uRe = GuardService.umbralReinicio(this), uRi = GuardService.umbralRiesgo(this);
                int tono = Double.isNaN(v) ? GRIS : v >= uRi ? ROJO : v > uRe ? AMBAR : VERDE;
                return new String[]{"" + tono, getString(R.string.e_temp, Registro.mostrar(this, v)),
                        det.contains("cargando") ? getString(R.string.e_charging) : "", "°"};
            }
            case "AP_LOCAL_INICIADO":   return new String[]{"" + VERDE, getString(R.string.e_ap_on), getString(R.string.e_ap_on_sub), "◉"};
            case "AP_LOCAL_DETENIDO":   return new String[]{"" + GRIS, getString(R.string.e_ap_off), "", "○"};
            case "AP_LOCAL_ERROR":      return new String[]{"" + AMBAR, getString(R.string.e_ap_err), det, "!"};
            case "AJUSTE":
                if (det.startsWith("sin_red")) {
                    return new String[]{"" + GRIS, getString(det.endsWith("true") ? R.string.e_nonet_on : R.string.e_nonet_off), "", "⚙"};
                }
                if (det.startsWith("umbrales")) {
                    String[] u = det.substring(det.indexOf('=') + 1).replace("°C", "").trim().split("/");
                    String d2 = u.length == 2 ? Registro.mostrar(this, parsearGrados(u[0])) + " / " + Registro.mostrar(this, parsearGrados(u[1])) : "";
                    return new String[]{"" + GRIS, getString(R.string.e_thresholds), d2, "⚙"};
                }
                return new String[]{"" + GRIS, getString(det.endsWith("true") ? R.string.e_screen_on : R.string.e_screen_off), "", "⚙"};
            default:
                return null; // PANTALLA_*, ESTADO, WIFI_ESTADO, LOGCAT_ERROR: ruido para el usuario
        }
    }

    // ---------------------------------------------------------------- utilidades

    private static double parsearGrados(String s) {
        try {
            return Double.parseDouble(s.replace("°C", "").replace("cargando", "").replace(',', '.').trim());
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    private static long parsearFecha(String s, long defecto) {
        if (s == null) return defecto;
        try {
            return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(s).getTime();
        } catch (Exception e) {
            return defecto;
        }
    }

    private String duracion(long ms) {
        long min = Math.max(0, ms / 60_000);
        if (min >= 24 * 60) return getString(R.string.dur_dh, (int) (min / 1440), (int) (min % 1440 / 60));
        if (min >= 60) return getString(R.string.dur_hm, (int) (min / 60), (int) (min % 60));
        return getString(R.string.dur_m, (int) min);
    }

    private String nombreDia(String yyyyMMdd) {
        Calendar hoy = Calendar.getInstance();
        String h = String.format(Locale.US, "%tF", hoy);
        hoy.add(Calendar.DAY_OF_YEAR, -1);
        String a = String.format(Locale.US, "%tF", hoy);
        if (yyyyMMdd.equals(h)) return getString(R.string.today);
        if (yyyyMMdd.equals(a)) return getString(R.string.yesterday);
        return yyyyMMdd.substring(8, 10) + "/" + yyyyMMdd.substring(5, 7);
    }

    private static String compacto(long n) {
        Locale l = Locale.getDefault();
        if (n >= 1_000_000) return String.format(l, "%.1f M", n / 1e6);
        if (n >= 1_000) return String.format(l, "%.1f k", n / 1e3);
        return String.valueOf(n);
    }

    // ---------------------------------------------------------------- diálogos

    private void mostrarAcerca() {
        TextView t = texto(getString(R.string.about_text), 15, cTexto, false);
        t.setPadding(dp(24), dp(12), dp(24), dp(8));
        t.setLineSpacing(0, 1.15f);
        ScrollView sv = new ScrollView(this);
        sv.addView(t);
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.about_title)
                .setView(sv)
                .setPositiveButton(R.string.about_close, null)
                .setNeutralButton(R.string.about_github, (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/Tournique80/wifi-guardian"))))
                .show();
    }

    private void editarUmbrales() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(24), dp(8), dp(24), 0);
        boolean f = Registro.fahrenheit(this);
        android.widget.NumberPicker pReinicio = selector(f ? 68 : 20, f ? 104 : 40,
                (int) Math.round(Registro.enUnidad(this, GuardService.umbralReinicio(this))));
        android.widget.NumberPicker pRiesgo = selector(f ? 68 : 20, f ? 113 : 45,
                (int) Math.round(Registro.enUnidad(this, GuardService.umbralRiesgo(this))));
        l.addView(texto(getString(R.string.th_restart) + (f ? " °F" : " °C"), 14, cTextoSec, false));
        l.addView(pReinicio);
        l.addView(texto(getString(R.string.th_risk) + (f ? " °F" : " °C"), 14, cTextoSec, false));
        l.addView(pRiesgo);
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.th_title)
                .setView(l)
                .setPositiveButton(R.string.th_save, (d, w) ->
                        guardarUmbrales(Registro.aCelsius(this, pReinicio.getValue()),
                                Registro.aCelsius(this, Math.max(pRiesgo.getValue(), pReinicio.getValue() + 1))))
                .setNeutralButton(R.string.th_reset, (d, w) ->
                        guardarUmbrales(GuardService.DEF_UMBRAL_REINICIO, GuardService.DEF_UMBRAL_RIESGO))
                .setNegativeButton(R.string.th_cancel, null)
                .show();
    }

    private void elegirUnidad() {
        final String[] codigos = {"", "C", "F"};
        String[] nombres = {getString(R.string.unit_auto, Registro.fahrenheit(this) ? "°F" : "°C"),
                getString(R.string.unit_c), getString(R.string.unit_f)};
        String actual = GuardService.prefs(this).getString(Registro.PREF_UNIDAD, "");
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.s_unit)
                .setSingleChoiceItems(nombres, Math.max(0, java.util.Arrays.asList(codigos).indexOf(actual)), (d, i) -> {
                    d.dismiss();
                    GuardService.prefs(this).edit().putString(Registro.PREF_UNIDAD, codigos[i]).apply();
                    ultimoGraficoMs = 0;
                    medidor.invalidate();
                    grafico.invalidate();
                    refrescar();
                })
                .setNegativeButton(R.string.th_cancel, null)
                .show();
    }

    private android.widget.NumberPicker selector(int min, int max, int valor) {
        android.widget.NumberPicker p = new android.widget.NumberPicker(this);
        p.setMinValue(min);
        p.setMaxValue(max);
        p.setValue(Math.max(min, Math.min(max, valor)));
        p.setWrapSelectorWheel(false);
        return p;
    }

    private void guardarUmbrales(double reinicio, double riesgo) {
        GuardService.prefs(this).edit()
                .putFloat(GuardService.PREF_UMBRAL_REINICIO, (float) reinicio)
                .putFloat(GuardService.PREF_UMBRAL_RIESGO, (float) riesgo)
                .apply();
        Registro.evento(this, "AJUSTE", "umbrales=" + Registro.grados(reinicio).replace(" °C", "") + "/"
                + Registro.grados(riesgo).replace(" °C", "") + " °C");
        ultimoGraficoMs = 0;
        refrescar();
    }

    // ---------------------------------------------------------------- piezas de UI

    private TextView texto(String s, float sp, int color, boolean negrita) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Graficos.fuente(negrita));
        return t;
    }

    private GradientDrawable fondo(int color, int radio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radio);
        return g;
    }

    private RippleDrawable ondulacion(int color, int radio) {
        return new RippleDrawable(ColorStateList.valueOf(Graficos.conAlfa(cAcento, 60)), fondo(color, radio), fondo(Color.WHITE, radio));
    }

    private LinearLayout tarjeta() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(18), dp(20), dp(18));
        l.setBackground(fondo(cTarjeta, dp(28)));
        return l;
    }

    private LinearLayout indicador(String etiqueta) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(16), dp(12), dp(14), dp(12));
        l.setBackground(fondo(cTarjeta, dp(24)));
        l.addView(texto(etiqueta, 12, cTextoSec, false));
        TextView v = texto("—", 22, cTexto, true);
        v.setPadding(0, dp(2), 0, 0);
        v.setSingleLine(true);
        l.addView(v);
        TextView s = texto("", 11, cTextoSec, false);
        s.setSingleLine(true);
        l.addView(s);
        return l;
    }

    private Switch interruptor(LinearLayout padre, String titulo, String detalle) {
        LinearLayout fila = new LinearLayout(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding(0, dp(16), 0, 0);
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.addView(texto(titulo, 15, cTexto, false));
        TextView d = texto(detalle, 13, cTextoSec, false);
        d.setPadding(0, dp(2), dp(10), 0);
        txt.addView(d);
        fila.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        fila.addView(sw);
        padre.addView(fila);
        return sw;
    }

    private TextView filaValor(LinearLayout padre, String titulo, View.OnClickListener accion) {
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.VERTICAL);
        fila.setPadding(0, dp(16), 0, dp(2));
        fila.addView(texto(titulo, 15, cTexto, false));
        TextView v = texto("", 13, cAcento, true);
        v.setPadding(0, dp(2), 0, 0);
        fila.addView(v);
        fila.setOnClickListener(accion);
        fila.setBackground(ondulacion(Color.TRANSPARENT, dp(12)));
        padre.addView(fila);
        return v;
    }

    private View filaEvento(int tono, String simbolo, String titulo, String detalle, String hora) {
        LinearLayout fila = new LinearLayout(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding(0, dp(8), 0, dp(8));
        TextView ic = texto(simbolo, 14, punto(tono), true);
        ic.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Graficos.conAlfa(punto(tono), 36));
        ic.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
        lp.rightMargin = dp(14);
        fila.addView(ic, lp);
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.addView(texto(titulo, 14, cTexto, false));
        if (!detalle.isEmpty()) txt.addView(texto(detalle, 12, cTextoSec, false));
        fila.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fila.addView(texto(hora, 13, cTextoSec, false));
        return fila;
    }

    private static LinearLayout.LayoutParams margenAbajo(int m) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = m;
        return lp;
    }
}
