package com.kenzobengy.peppefly;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.Bundle;
import java.io.*;

/** Prove automatiche su telefono simulato: avvio, schermate, decodifica sicura. */
public class Prova extends Instrumentation {
    private final StringBuilder o = new StringBuilder(); private int male;
    interface P { void fai() throws Throwable; }
    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }
    private void d(String s) { o.append(s).append('\n'); android.util.Log.i("PROVA", s); }
    private void t(String n, P p) { try { p.fai(); d("OK " + n); } catch (Throwable e) { male++; d("ERRORE " + n + " " + App.traccia(e)); } }
    private static void ver(boolean b, String s) { if (!b) throw new AssertionError(s); }
    private void foto(String n) throws Exception { File f = new File(getTargetContext().getExternalFilesDir("prove"), n + ".png"); Bitmap b = getUiAutomation().takeScreenshot(); try (OutputStream u = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 90, u); } }
    private static Object campo(Object x, String n) throws Exception { java.lang.reflect.Field f = x.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(x); }
    @Override public void onStart() {
        super.onStart(); Drone r = Drone.I; Activity[] e = new Activity[1];
        d("kit: " + (App.erroreKit == null ? "caricato" : App.traccia(App.erroreKit)));
        t("avvio", () -> { r.finto = true; e[0] = startActivitySync(new Intent(getTargetContext(), MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); Thread.sleep(2500); foto("1avvio"); });
        t("schermate", () -> { App.erroreKit = null; r.stato = Drone.Stato.REGISTRATO; Thread.sleep(1200); foto("2cavo"); r.radiocomando = true; Thread.sleep(1200); foto("3radio"); r.accesso = true; r.collegato = true; r.modello = "Mavic Mini"; Thread.sleep(1200); foto("4accesso"); r.accesso = false; });
        for (String n : new String[]{"intero", "rinfresco", "rinfresco43"}) t("video " + n, () -> {
            Schermo s = (Schermo) campo(e[0], "schermo"); long[] q = new long[1]; runOnMainSync(() -> { s.spegni(); s.setModo(Schermo.SICURA); s.accendi(); q[0] = s.quadri(); }); Thread.sleep(1500); ver(r.video != null, "video non agganciato");
            byte[] v; try (InputStream i = getContext().getAssets().open(n + ".h264")) { ByteArrayOutputStream u = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int k; while ((k = i.read(b)) > 0) u.write(b, 0, k); v = u.toByteArray(); }
            int pezzo = v.length / 200; for (int i = 0, g = 0; i < v.length; i += pezzo, g++) { int l = Math.min(pezzo, v.length - i); byte[] b = java.util.Arrays.copyOfRange(v, i, i + l); r.pacchettiVideo++; r.ultimoVideo = r.ultimoDato = r.ultimaBatteria = System.currentTimeMillis(); r.batteria = 76; r.quota = 32.4f; r.velocita = 3.2f; r.satelliti = 14; r.segnale = 92; r.inVolo = true; r.modo = "P-GPS"; r.casa = r.posizione = true; r.casaLat = 38.1157; r.casaLon = 13.3615; r.lat = 38.1168; r.lon = 13.3630; r.video.onReceive(b, l); if (g == 150) foto("5" + n); Thread.sleep(25); }
            Thread.sleep(500); long k = s.quadri() - q[0]; d("   quadri mostrati " + k); ver(k > 20, "pochi quadri"); });
        t("distanza", () -> { ver(Math.abs(Drone.metri(38, 13, 38.001, 13) - 111.2) < .3, "" + Drone.metri(38, 13, 38.001, 13)); r.casa = false; ver(r.distanza() == -1, "senza casa"); r.casa = true; d("   " + r.distanza()); });
        t("opzioni", () -> { runOnMainSync(() -> { try { java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("decodifica"); m.setAccessible(true); m.invoke(e[0]); m = MainActivity.class.getDeclaredMethod("copia"); m.setAccessible(true); m.invoke(e[0]); } catch (Exception x) { throw new RuntimeException(x); } }); Thread.sleep(800); foto("6opzioni"); });
        d(Diario.testo()); d(male == 0 ? "TUTTO OK" : "FALLITI " + male); Bundle b = new Bundle(); b.putString("stream", o.toString()); finish(male == 0 ? Activity.RESULT_OK : 1, b);
    }
}
