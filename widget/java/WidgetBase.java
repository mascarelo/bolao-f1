package com.bolao.f1;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/** Parte comum dos widgets do Bolão F1: atualização, tamanho ajustável e toque que abre os Palpites. */
public abstract class WidgetBase extends AppWidgetProvider {
    static final String TICK = "com.bolao.f1.WIDGET_TICK";

    abstract int layout(boolean vertical);
    abstract float escala(int w, int h, boolean vertical, WidgetDados.Gp g);
    abstract void preencher(Context c, RemoteViews v, WidgetDados.Gp g, long agora, float esc, int w, int h, boolean vertical);

    static float lim(float s) { return Math.max(0.5f, Math.min(1.9f, s)); }

    static void tam(RemoteViews v, int id, float sp) { v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp); }

    int[] tamanho(AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        return new int[] { w > 0 ? w : 250, h > 0 ? h : 120 };
    }

    /** Pódio guardado pelo app (entre uma temporada e outra o widget mostra ele). Null se não houver. */
    static String[] campeao(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences(WidgetDados.PREFS, Context.MODE_PRIVATE);
        String n = p.getString("camp_nome", null);
        if (n == null) return null;
        return new String[] { n, String.valueOf(p.getInt("camp_ano", 0)), String.valueOf(p.getInt("camp_pts", 0)), p.getBoolean("camp_emp", false) ? "1" : "0", p.getString("camp_podio", "[]") };
    }

    void desenharCampeao(Context c, AppWidgetManager m, int id, String[] k, int w, int h) {
        boolean vert = w < 1.35f * h;
        RemoteViews v = new RemoteViews(c.getPackageName(), vert ? R.layout.widget_campeao : R.layout.widget_campeao_h);
        float esc = Math.max(0.7f, Math.min(1.5f, Math.min(w / (vert ? 200f : 300f), h / (vert ? 200f : 150f))));
        boolean emp = "1".equals(k[3]);
        v.setTextViewText(R.id.cp_k, (emp ? "Campeões do bolão " : "Campeão do bolão ") + k[1]);
        v.setTextViewText(R.id.cp_s, "🏆 " + k[0] + " · " + k[2] + " pontos");
        tam(v, R.id.cp_k, (vert ? 14 : 15) * esc); tam(v, R.id.cp_s, 11 * esc);
        v.setViewVisibility(R.id.cp_logo, (h < 110 || (vert && w < 150)) ? View.GONE : View.VISIBLE);
        int[] colI = { R.id.cp_c0, R.id.cp_c1, R.id.cp_c2 }, crown = { R.id.cp_cr0, R.id.cp_cr1, R.id.cp_cr2 };
        int[] av = { R.id.cp_av0, R.id.cp_av1, R.id.cp_av2 }, nm = { R.id.cp_nm0, R.id.cp_nm1, R.id.cp_nm2 }, pt = { R.id.cp_pt0, R.id.cp_pt1, R.id.cp_pt2 };
        int[][] bl = { { R.id.cp_b01, R.id.cp_b02, R.id.cp_b03 }, { R.id.cp_b11, R.id.cp_b12, R.id.cp_b13 }, { R.id.cp_b21, R.id.cp_b22, R.id.cp_b23 } };
        try {
            org.json.JSONArray a = new org.json.JSONArray(k[4]);
            // ordem na tela: 2º à esquerda, 1º no centro, 3º à direita
            int[] ordem = { 1, 0, 2 };
            for (int i = 0; i < 3; i++) {
                int q = ordem[i];
                org.json.JSONObject o = q < a.length() ? a.optJSONObject(q) : null;
                if (o == null) { v.setViewVisibility(colI[i], View.GONE); continue; }
                int pos = Math.max(1, Math.min(3, o.optInt("p", q + 1)));
                String nome = o.optString("n", "");
                v.setViewVisibility(colI[i], View.VISIBLE);
                v.setViewVisibility(crown[i], pos == 1 ? View.VISIBLE : View.GONE);
                v.setTextViewText(av[i], nome.isEmpty() ? "?" : nome.substring(0, 1).toUpperCase(WidgetFmt.PT));
                v.setInt(av[i], "setBackgroundResource", pos == 1 ? R.drawable.widget_avatar_ouro : R.drawable.widget_avatar);
                v.setTextViewText(nm[i], nome);
                v.setTextViewText(pt[i], o.optInt("t", 0) + " pts");
                tam(v, nm[i], 12.5f * esc); tam(v, pt[i], 10 * esc);
                for (int b = 0; b < 3; b++) {
                    v.setViewVisibility(bl[i][b], b + 1 == pos ? View.VISIBLE : View.GONE);
                    if (b + 1 == pos) { v.setTextViewText(bl[i][b], pos + "º"); }
                }
            }
        } catch (Exception e) { /* sem pódio: fica só o título */ }
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("bolaof1://campeoes"));
        i.setPackage(c.getPackageName());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.wg_root, PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
    }

    void desenhar(Context c, AppWidgetManager m, int id, boolean rede) {
        int[] t = tamanho(m, id);
        boolean vert = t[0] < 1.35f * t[1]; // mais alto que largo: título em cima e linhas embaixo
        RemoteViews v = new RemoteViews(c.getPackageName(), layout(vert));
        long agora = System.currentTimeMillis();
        WidgetDados.Gp g = null;
        try { g = WidgetDados.proximo(c, agora, rede); } catch (Exception e) { /* mostra aviso abaixo */ }
        // entre uma temporada e outra (sem GP, ou o próximo está a mais de 30 dias): mostra o campeão do bolão
        String[] camp = campeao(c);
        if (camp != null && (g == null || (g.corrida - agora > 30L * 86400000L && g.ano > 0 && String.valueOf(g.ano - 1).equals(camp[1])))) {
            desenharCampeao(c, m, id, camp, t[0], t[1]);
            return;
        }
        float esc = escala(t[0], t[1], vert, g);

        // esconde partes quando o widget fica pequeno
        v.setViewVisibility(R.id.wg_left, (!vert && t[0] < 150) ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.wg_logo, (t[0] < 160 || t[1] < 90 || (!vert && t[0] < 230)) ? View.GONE : View.VISIBLE);
        float eh = Math.min(esc, 1.5f);
        tam(v, R.id.wg_titulo, 16 * eh); tam(v, R.id.wg_sub, 11 * eh); tam(v, R.id.wg_data, 12 * eh);
        try {
            if (g == null) {
                v.setTextViewText(R.id.wg_titulo, "Bolão F1");
                v.setTextViewText(R.id.wg_sub, "Abra o app");
                v.setTextViewText(R.id.wg_data, "para carregar");
            } else {
                v.setTextViewText(R.id.wg_titulo, g.nome);
                v.setTextViewText(R.id.wg_sub, "Corrida");
                v.setTextViewText(R.id.wg_data, WidgetFmt.dataHora(g.corrida));
                preencher(c, v, g, agora, esc, t[0], t[1], vert);
            }
        } catch (Exception e) { /* nunca derruba o widget */ }

        Intent i;
        if (g != null && g.rodada > 0) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("bolaof1://palpites?round=" + g.rodada + "&y=" + g.ano));
            i.setPackage(c.getPackageName());
        } else {
            i = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            if (i == null) i = new Intent();
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.wg_root, pi);
        m.updateAppWidget(id, v);
    }

    void tudo(Context c, boolean rede) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, getClass()))) desenhar(c, m, id, rede);
    }

    PendingIntent alarme(Context c) {
        Intent i = new Intent(c, getClass()); i.setAction(TICK);
        return PendingIntent.getBroadcast(c, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    void agendar(Context c) {
        try {
            AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (a != null) a.setAndAllowWhileIdle(AlarmManager.RTC, System.currentTimeMillis() + 60000, alarme(c));
        } catch (Exception e) { /* ignora */ }
    }

    @Override public void onUpdate(final Context c, final AppWidgetManager m, final int[] ids) {
        final PendingResult pr = goAsync();
        new Thread(new Runnable() { public void run() {
            try { for (int id : ids) desenhar(c, m, id, true); agendar(c); } finally { pr.finish(); }
        } }).start();
    }

    @Override public void onAppWidgetOptionsChanged(final Context c, final AppWidgetManager m, final int id, Bundle o) {
        final PendingResult pr = goAsync();
        new Thread(new Runnable() { public void run() {
            try { desenhar(c, m, id, false); } finally { pr.finish(); }
        } }).start();
    }

    @Override public void onReceive(final Context c, Intent in) {
        if (TICK.equals(in.getAction())) {
            final PendingResult pr = goAsync();
            new Thread(new Runnable() { public void run() {
                try { tudo(c, true); agendar(c); } finally { pr.finish(); }
            } }).start();
        } else super.onReceive(c, in);
    }

    @Override public void onEnabled(Context c) { agendar(c); }

    @Override public void onDisabled(Context c) {
        try { AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE); if (a != null) a.cancel(alarme(c)); } catch (Exception e) { /* ignora */ }
    }
}
