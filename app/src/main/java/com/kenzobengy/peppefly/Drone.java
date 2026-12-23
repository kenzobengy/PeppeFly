package com.kenzobengy.peppefly;

import android.content.Context;

/** Stato del collegamento e ultimi dati letti dal drone. Le chiamate a DJI stanno tutte in KitDji. */
public class Drone {
    static final Drone I = new Drone();
    interface Video { void dati(byte[] d, int n); }
    enum Stato { FERMO, REGISTRO, REGISTRATO, RIFIUTATO }
    volatile Stato stato = Stato.FERMO;
    volatile String messaggio = "", modello = "", modo = "";
    volatile boolean radiocomando, collegato, inVolo, casa, posizione, accesso;
    volatile int batteria = -1, satelliti = -1, gps = -1, segnale = -1;
    volatile double lat, lon, casaLat, casaLon; volatile float quota, velocita, salita;
    volatile long ultimoDato, ultimaBatteria, ultimoVideo, pacchettiVideo;
    volatile Video video;
    void arrivoVideo(byte[] d, int n) { ultimoVideo = System.currentTimeMillis(); pacchettiVideo++; Video v = video; if (v != null) try { v.dati(d, n); } catch (Throwable e) { Diario.scrivi("video: " + e); } }
    void azzera() { collegato = radiocomando = casa = posizione = inVolo = false; batteria = satelliti = gps = segnale = -1; modello = modo = ""; ultimoDato = ultimaBatteria = 0; }

    /** Solo per le prove automatiche: dati finti al posto del drone. */
    boolean finto; private long inizioRegistro;
    void registra(Context c) {
        if (finto || stato == Stato.REGISTRO || stato == Stato.REGISTRATO) return;
        stato = Stato.REGISTRO; messaggio = ""; inizioRegistro = System.currentTimeMillis();
        try { KitDji.registra(c); } catch (Throwable e) { stato = Stato.RIFIUTATO; messaggio = String.valueOf(e); Diario.scrivi("registrazione impossibile: " + App.traccia(e)); }
    }
    /** Da chiamare circa due volte al secondo. */
    void controlla() {
        if (!finto && stato == Stato.REGISTRO && System.currentTimeMillis() - inizioRegistro > 60_000) { stato = Stato.RIFIUTATO; messaggio = "DJI non ha risposto."; Diario.scrivi("registrazione senza risposta"); }
        if (!finto && stato == Stato.REGISTRATO) KitDji.controlla(); }
    void accedi(Context c) { try { KitDji.accedi(c); } catch (Throwable e) { Diario.scrivi("accesso: " + e); } }
    static boolean valida(double a, double o) { return !Double.isNaN(a) && !Double.isNaN(o) && Math.abs(a) <= 90 && Math.abs(o) <= 180 && (Math.abs(a) > 1e-6 || Math.abs(o) > 1e-6); }
    /** Metri in linea d'aria dal punto casa, oppure -1 se non si può sapere. */
    double distanza() { return casa && posizione ? metri(casaLat, casaLon, lat, lon) : -1; }
    static double metri(double a1, double o1, double a2, double o2) {
        double r = Math.PI / 180, x = Math.sin((a2 - a1) * r / 2), y = Math.sin((o2 - o1) * r / 2);
        return 12742000 * Math.asin(Math.min(1, Math.sqrt(x * x + Math.cos(a1 * r) * Math.cos(a2 * r) * y * y)));
    }
}
