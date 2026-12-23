package com.kenzobengy.peppefly;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.usb.UsbManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper()); private Schermo schermo; private TextView stato, centro, video, azione;
    private final Map<String, TextView> dati = new LinkedHashMap<>(); private boolean chiesti; private Runnable suAzione;
    private final Runnable giro = new Runnable() { @Override public void run() { Drone.I.controlla(); mostra(); h.postDelayed(this, 500); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Diario.scrivi("PeppeFly " + versione() + " · Android " + Build.VERSION.RELEASE + " · " + Build.MANUFACTURER + " " + Build.MODEL);
        FrameLayout r = new FrameLayout(this); r.setBackgroundColor(Color.BLACK); schermo = new Schermo(this); r.addView(schermo, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout alto = riga(); alto.setBackgroundColor(0xB0101820); stato = testo(15, true); alto.addView(stato, new LinearLayout.LayoutParams(0, -2, 1)); video = testo(12, false); video.setTextColor(0xFFB0BEC5); alto.addView(video);
        TextView menu = bottone("Opzioni"); menu.setOnClickListener(x -> menu()); LinearLayout.LayoutParams lm = new LinearLayout.LayoutParams(-2, dp(48)); lm.leftMargin = dp(12); alto.addView(menu, lm);
        LinearLayout basso = riga(); basso.setBackgroundColor(0xB0101820);
        for (String n : new String[]{"Batteria", "Quota", "Distanza", "Velocità", "GPS", "Segnale"}) { LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); TextView e = testo(11, false); e.setText(n); e.setTextColor(0xFFB0BEC5); e.setGravity(Gravity.CENTER); TextView d = testo(18, true); d.setText("—"); d.setSingleLine(); d.setGravity(Gravity.CENTER); c.addView(e, new LinearLayout.LayoutParams(-1, -2)); c.addView(d, new LinearLayout.LayoutParams(-1, -2)); basso.addView(c, new LinearLayout.LayoutParams(0, -2, 1)); dati.put(n, d); }
        LinearLayout m = new LinearLayout(this); m.setOrientation(LinearLayout.VERTICAL); m.setGravity(Gravity.CENTER); centro = testo(17, false); centro.setGravity(Gravity.CENTER); centro.setLineSpacing(0, 1.2f); centro.setShadowLayer(6, 0, 0, Color.BLACK); m.addView(centro); azione = bottone(""); LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(-2, dp(48)); la.topMargin = dp(14); m.addView(azione, la); azione.setOnClickListener(x -> { if (suAzione != null) suAzione.run(); });
        FrameLayout.LayoutParams lc = new FrameLayout.LayoutParams(-1, -1); lc.setMargins(dp(60), dp(60), dp(60), dp(70)); r.addView(m, lc);
        r.addView(alto, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP)); r.addView(basso, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        r.setOnApplyWindowInsetsListener((x, i) -> { DisplayCutout c = i.getDisplayCutout(); int s = dp(14) + (c == null ? 0 : c.getSafeInsetLeft()), d = dp(14) + (c == null ? 0 : c.getSafeInsetRight()); alto.setPadding(s, dp(4), d, dp(4)); basso.setPadding(s, dp(6), d, dp(8)); return i; });
        setContentView(r); collegamentoUsb(getIntent());
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); collegamentoUsb(i); }
    /** Il cavo del radiocomando appena inserito: si avvisa il kit DJI. */
    private void collegamentoUsb(Intent i) { if (i != null && UsbManager.ACTION_USB_ACCESSORY_ATTACHED.equals(i.getAction())) { Diario.scrivi("radiocomando inserito"); try { sendBroadcast(new Intent(dji.sdk.sdkmanager.DJISDKManager.USB_ACCESSORY_ATTACHED)); } catch (Throwable e) { Diario.scrivi("cavo: " + e); } } }
    @Override protected void onResume() { super.onResume(); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN); if (App.erroreKit == null) schermo.accendi(); h.removeCallbacks(giro); h.post(giro); permessi(); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(giro); schermo.spegni(); }
    private String[] mancanti() { List<String> l = new ArrayList<>(); for (String p : new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.READ_PHONE_STATE}) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) l.add(p); return l.toArray(new String[0]); }
    private void permessi() { if (App.erroreKit != null) return; String[] m = mancanti(); if (m.length > 0 && !chiesti) { chiesti = true; requestPermissions(m, 1); } else if (m.length == 0 && Drone.I.stato == Drone.Stato.FERMO) Drone.I.registra(this); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { for (int i = 0; i < p.length && i < r.length; i++) Diario.scrivi(p[i].substring(p[i].lastIndexOf('.') + 1) + (r[i] == 0 ? " concesso" : " negato")); if (Drone.I.stato == Drone.Stato.FERMO) Drone.I.registra(this); }

    private void mostra() {
        Drone d = Drone.I; long ora = System.currentTimeMillis(); boolean fermo = schermo.controlla(), arriva = ora - d.ultimoVideo < 2000, vivi = d.collegato && ora - d.ultimoDato < 3000;
        String s, m = "", a = null; Runnable f = null; int col = 0xFFFFB74D;
        if (App.erroreKit != null) { s = "Kit DJI non avviato"; m = "Questo telefono non riesce ad avviare il kit DJI.\nCopia i dettagli e incollali in chat."; a = "Copia dettagli"; f = this::copia; col = 0xFFEF5350; }
        else if (d.stato == Drone.Stato.FERMO) { s = "In attesa dei permessi"; m = "PeppeFly ha bisogno di Posizione e Telefono:\nli richiede il kit DJI per registrarsi."; a = "Continua"; f = () -> { if (mancanti().length > 0) requestPermissions(mancanti(), 1); else d.registra(this); }; }
        else if (d.stato == Drone.Stato.REGISTRO) { s = "Registrazione a DJI…"; m = "Serve internet solo per questo passaggio."; }
        else if (d.stato == Drone.Stato.RIFIUTATO) { s = "Registrazione non riuscita"; m = d.messaggio + "\n\nControlla che internet sia attivo e riprova."; a = "Riprova"; f = () -> d.registra(this); col = 0xFFEF5350; }
        else if (!d.radiocomando && !d.collegato) { s = "Pronta: collega il radiocomando"; m = "1. Chiudi DJI Fly con \"Termina forzatamente\"\n2. Accendi drone e radiocomando\n3. Collega il cavo e, se richiesto, scegli PeppeFly"; }
        else if (!d.collegato) { s = "Radiocomando collegato, cerco il drone…"; m = "Accendi il drone e aspetta qualche secondo."; }
        else if (d.accesso) { s = d.modello; m = "DJI chiede di accedere con il tuo account."; a = "Accedi a DJI"; f = () -> d.accedi(this); }
        else { s = d.modello + (vivi ? d.inVolo ? " · in volo" : " · a terra" : " · dati fermi") + (d.modo.isEmpty() || d.modo.equals("null") ? "" : " · " + d.modo); col = vivi ? 0xFF81C784 : 0xFFEF5350; if (!arriva) m = "Aspetto il video dal drone…"; else if (fermo) { m = "Il video arriva ma l'immagine è ferma.\nProva un'altra decodifica da Opzioni."; } }
        stato.setText(s); stato.setTextColor(col); centro.setText(m); suAzione = f; azione.setVisibility(a == null ? View.GONE : View.VISIBLE); if (a != null) azione.setText(a);
        video.setText(!schermo.avviso.isEmpty() ? schermo.avviso : arriva ? "video: " + schermo.inUso() : "");
        metti("Batteria", ora - d.ultimaBatteria < 10000 && d.batteria >= 0 ? d.batteria + "%" : null, d.batteria < 20 ? 0xFFEF5350 : d.batteria < 35 ? 0xFFFFB74D : Color.WHITE);
        metti("Quota", vivi ? String.format(Locale.ITALY, "%.1f m", d.quota) : null, Color.WHITE); double x = d.distanza(); metti("Distanza", vivi && x >= 0 ? Math.round(x) + " m" : null, Color.WHITE);
        metti("Velocità", vivi ? String.format(Locale.ITALY, "%.1f m/s", d.velocita) : null, Color.WHITE); metti("GPS", vivi && d.satelliti >= 0 ? d.satelliti + " sat" : null, d.satelliti < 8 ? 0xFFFFB74D : Color.WHITE); metti("Segnale", d.collegato && d.segnale >= 0 ? d.segnale + "%" : null, d.segnale < 40 ? 0xFFFFB74D : Color.WHITE);
    }
    private void metti(String n, String s, int col) { TextView t = dati.get(n); t.setText(s == null ? "—" : s); t.setTextColor(s == null ? 0xFF78909C : col); }
    private void menu() { new AlertDialog.Builder(this).setTitle("Opzioni").setItems(new String[]{"Decodifica video", "Copia dettagli per l'assistenza", "Informazioni"}, (d, i) -> { if (i == 0) decodifica(); else if (i == 1) copia(); else new AlertDialog.Builder(this).setTitle("PeppeFly " + versione()).setMessage("Prima versione: collegamento, dati di volo e video dal vivo.\nNon invia comandi al drone.\n\nIdeazione: Giuseppe Madonia").setPositiveButton("Chiudi", null).show(); }).show(); }
    private void decodifica() { new AlertDialog.Builder(this).setTitle("Decodifica video").setSingleChoiceItems(new String[]{"Automatica (consigliata)", "Chip: più veloce", "Sicura: se l'immagine si blocca"}, schermo.modo(), (d, i) -> { schermo.setModo(i); d.dismiss(); }).setNegativeButton("Annulla", null).show(); }
    private void copia() { Drone d = Drone.I; String t = "PeppeFly " + versione() + " · Android " + Build.VERSION.RELEASE + " · " + Build.MANUFACTURER + " " + Build.MODEL + "\nstato " + d.stato + " " + d.messaggio + " | radiocomando " + d.radiocomando + " drone " + d.collegato + " " + d.modello + "\nvideo: pacchetti " + d.pacchettiVideo + " quadri " + schermo.quadri() + " decodifica " + schermo.modo() + " in uso " + schermo.inUso() + "\n" + (App.erroreKit == null ? "" : App.traccia(App.erroreKit)) + "\n" + Diario.testo() + "\n" + App.chiusure(this); getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("PeppeFly", t)); Toast.makeText(this, "Copiato: incollalo in chat", Toast.LENGTH_LONG).show(); }
    private String versione() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; } }
    private LinearLayout riga() { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView testo(int sp, boolean forte) { TextView t = new TextView(this); t.setTextSize(sp); t.setTextColor(Color.WHITE); if (forte) t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
    private TextView bottone(String s) { TextView t = testo(15, true); t.setText(s); t.setGravity(Gravity.CENTER); t.setPadding(dp(18), 0, dp(18), 0); GradientDrawable g = new GradientDrawable(); g.setColor(0xFF1565C0); g.setCornerRadius(dp(10)); t.setBackground(g); return t; }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
