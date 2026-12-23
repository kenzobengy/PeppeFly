package com.kenzobengy.peppefly;

import android.content.*;
import android.graphics.SurfaceTexture;
import android.view.*;
import android.widget.FrameLayout;
import dji.sdk.codec.DJICodecManager;

/** Riquadro del video dal vivo: sceglie tra decodificatore del chip e decodificatore sicuro. */
public class Schermo extends FrameLayout implements TextureView.SurfaceTextureListener {
    static final int AUTO = 0, CHIP = 1, SICURA = 2;
    private final SharedPreferences sp; private TextureView v; private DJICodecManager chip; private DecoderSicuro sicuro;
    private boolean acceso, usaSicuro; private int vw = 16, vh = 9; private long ultimoQuadro, pacchettiPrima, quadri; private long inizioDati;
    String avviso = "";
    public Schermo(Context c) { super(c); sp = c.getSharedPreferences("video", 0); setBackgroundColor(0xFF000000); }
    int modo() { return sp.getInt("modo", AUTO); }
    void setModo(int m) { sp.edit().putInt("modo", m).putBoolean("chipFermo", false).apply(); avviso = ""; Diario.scrivi("decodifica scelta: " + m); if (acceso) { spegni(); accendi(); } }
    String inUso() { return usaSicuro ? "sicura" : "chip"; }
    long quadri() { return quadri; }
    void accendi() { if (acceso) return; acceso = true; usaSicuro = modo() == SICURA || modo() == AUTO && sp.getBoolean("chipFermo", false); nuovaVista(); }
    /** Ogni cambio usa una superficie nuova: due decodificatori sulla stessa si bloccano a vicenda. */
    private void nuovaVista() { removeAllViews(); v = new TextureView(getContext()); v.setSurfaceTextureListener(this); addView(v, new LayoutParams(-1, -1, Gravity.CENTER)); ultimoQuadro = 0; inizioDati = 0; pacchettiPrima = Drone.I.pacchettiVideo; }
    void spegni() { if (!acceso) return; acceso = false; Drone.I.video = null; ferma(); removeAllViews(); v = null; }
    private void ferma() {
        Drone.I.video = null; if (chip != null) { try { chip.cleanSurface(); chip.destroyCodec(); } catch (Throwable e) { Diario.scrivi("chiusura chip: " + e); } chip = null; }
        if (sicuro != null) { sicuro.chiudi(); sicuro = null; }
    }
    @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
        if (!acceso || v == null || v.getSurfaceTexture() != t) return;
        Diario.scrivi("schermo video pronto, decodifica " + inUso());
        if (usaSicuro) { DecoderSicuro d = sicuro = new DecoderSicuro(new Surface(t), this::iniziale, (a, b) -> post(() -> { vw = a; vh = b; requestLayout(); })); Drone.I.video = d::dati; }
        else try { DJICodecManager m = chip = new DJICodecManager(getContext().getApplicationContext(), t, w, h); Drone.I.video = m::sendDataToDecoder; } catch (Throwable e) { Diario.scrivi("decodifica chip: " + e); if (modo() == AUTO) post(this::passaASicura); }
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { if (chip != null) try { chip.onSurfaceSizeChanged(w, h, 0); } catch (Throwable ignored) { } }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) { if (v != null && v.getSurfaceTexture() == t) ferma(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { quadri++; ultimoQuadro = System.currentTimeMillis(); if (chip != null) try { int a = chip.getVideoWidth(), b = chip.getVideoHeight(); if (a > 0 && b > 0 && (a != vw || b != vh)) { vw = a; vh = b; Diario.scrivi("video " + a + "×" + b); requestLayout(); } } catch (Throwable ignored) { } }
    /** wm160 è la sigla interna DJI del Mavic Mini. */
    private byte[] iniziale(int w, int h) { int r = getResources().getIdentifier("iframe_" + w + "x" + h + "_wm160", "raw", getContext().getPackageName()); if (r == 0) return null; try (java.io.InputStream i = getResources().openRawResource(r)) { return leggi(i); } catch (Exception e) { return null; } }
    private static byte[] leggi(java.io.InputStream i) throws java.io.IOException { java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n); return o.toByteArray(); }
    private void passaASicura() { if (!acceso || usaSicuro) return; Diario.scrivi("il chip non mostra immagini: passo alla decodifica sicura"); sp.edit().putBoolean("chipFermo", true).apply(); avviso = "Il chip si è bloccato: uso la decodifica sicura"; ferma(); usaSicuro = true; nuovaVista(); }
    /** Vero se arrivano dati video ma l'immagine è ferma. Da chiamare circa due volte al secondo. */
    boolean controlla() {
        if (!acceso) return false; long ora = System.currentTimeMillis(), p = Drone.I.pacchettiVideo; boolean arrivano = p > pacchettiPrima; pacchettiPrima = p;
        if (!arrivano) { inizioDati = 0; return false; }
        if (inizioDati == 0) inizioDati = ora;
        boolean fermo = ora - Math.max(ultimoQuadro, inizioDati) > 4000;
        if (fermo && !usaSicuro && modo() == AUTO) { passaASicura(); return false; }
        if (fermo) Diario.scrivi("arrivano dati video ma l'immagine è ferma (" + inUso() + ")");
        return fermo;
    }
    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { if (v == null) return; int w = r - l, h = b - t, a = w, c = w * vh / vw; if (c > h) { c = h; a = h * vw / vh; } int x = (w - a) / 2, y = (h - c) / 2; v.layout(x, y, x + a, y + c); }
}
