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
        int[] colI = { R.id.cp_c0, R.id.cp_c1, R.id.cp_c2 };
        int[][] X = { { R.id.cp_x01, R.id.cp_x02, R.id.cp_x03 }, { R.id.cp_x11, R.id.cp_x12, R.id.cp_x13 }, { R.id.cp_x21, R.id.cp_x22, R.id.cp_x23 } };
        int[][] AV = { { R.id.cp_av01, R.id.cp_av02, R.id.cp_av03 }, { R.id.cp_av11, R.id.cp_av12, R.id.cp_av13 }, { R.id.cp_av21, R.id.cp_av22, R.id.cp_av23 } };
        int[][] NM = { { R.id.cp_nm01, R.id.cp_nm02, R.id.cp_nm03 }, { R.id.cp_nm11, R.id.cp_nm12, R.id.cp_nm13 }, { R.id.cp_nm21, R.id.cp_nm22, R.id.cp_nm23 } };
        int[][] PT = { { R.id.cp_pt01, R.id.cp_pt02, R.id.cp_pt03 }, { R.id.cp_pt11, R.id.cp_pt12, R.id.cp_pt13 }, { R.id.cp_pt21, R.id.cp_pt22, R.id.cp_pt23 } };
        int[][] BL = { { R.id.cp_bl01, R.id.cp_bl02, R.id.cp_bl03 }, { R.id.cp_bl11, R.id.cp_bl12, R.id.cp_bl13 }, { R.id.cp_bl21, R.id.cp_bl22, R.id.cp_bl23 } };
        try {
            org.json.JSONArray a = new org.json.JSONArray(k[4]);
            int[] ordem = { 1, 0, 2 }; // na tela: 2º à esquerda, 1º no centro, 3º à direita
            for (int i = 0; i < 3; i++) {
                int q = ordem[i];
                org.json.JSONObject o = q < a.length() ? a.optJSONObject(q) : null;
                if (o == null) { v.setViewVisibility(colI[i], View.GONE); continue; }
                int pos = Math.max(1, Math.min(3, o.optInt("p", q + 1)));
                String nome = o.optString("n", "");
                v.setViewVisibility(colI[i], View.VISIBLE);
                for (int s = 0; s < 3; s++) v.setViewVisibility(X[i][s], s + 1 == pos ? View.VISIBLE : View.GONE);
                int s = pos - 1;
                v.setTextViewText(AV[i][s], nome.isEmpty() ? "?" : nome.substring(0, 1).toUpperCase(WidgetFmt.PT));
                v.setTextViewText(NM[i][s], nome);
                v.setTextViewText(PT[i][s], o.optInt("t", 0) + " pts");
                v.setTextViewText(BL[i][s], pos + "º");
                tam(v, NM[i][s], 13.5f * esc); tam(v, PT[i][s], 10.5f * esc); tam(v, BL[i][s], 13 * esc);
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
