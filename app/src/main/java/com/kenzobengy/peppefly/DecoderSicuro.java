package com.kenzobengy.peppefly;

import android.media.*;
import android.view.Surface;
import java.nio.ByteBuffer;
import java.util.concurrent.*;

/** Decodificatore software di Android: più lento di quello del chip, ma sempre disponibile. */
public class DecoderSicuro {
    public interface Misura { void nuova(int w, int h); }
    private static class F { byte[] d; boolean chiave, parametri; F(byte[] d, boolean c, boolean p) { this.d = d; chiave = c; parametri = p; } }
    private final ArrayBlockingQueue<byte[]> arrivi = new ArrayBlockingQueue<>(400);
    private final Surface s; private final Misura m; private volatile boolean vivo = true, perso; private final Thread t;
    volatile long usciti, entrati; private long pts; private boolean partito; private MediaCodec c; private int senzaChiave;
    public DecoderSicuro(Surface s, Misura m) { this.s = s; this.m = m; t = new Thread(this::gira, "decoder sicuro"); t.start(); }
    /** Chiamato dal filo del collegamento: non deve mai fermarsi ad aspettare. */
    public void dati(byte[] d, int n) { if (vivo && !arrivi.offer(java.util.Arrays.copyOf(d, n))) perso = true; }
    private void gira() {
        FlussoH264 fl = new FlussoH264((d, k, p) -> metti(new F(d, k, p)));
        while (vivo) try {
            if (perso) { perso = false; arrivi.clear(); fl.azzera(); partito = false; Diario.scrivi("decoder sicuro in ritardo, riparto dal prossimo fotogramma intero"); }
            byte[] d = arrivi.poll(10, TimeUnit.MILLISECONDS); if (d != null) fl.aggiungi(d, d.length); svuota();
        } catch (InterruptedException e) { break; } catch (Throwable e) { Diario.scrivi("decoder sicuro: " + e); libera(); partito = false; try { Thread.sleep(300); } catch (InterruptedException x) { break; } }
        libera(); s.release();
    }
    private void metti(F f) {
        try {
            if (!partito) {
                // si parte da un fotogramma intero; se il drone non ne manda, dopo un po' si prova dai parametri
                if (!f.chiave && !(f.parametri && ++senzaChiave > 3)) return;
                Diario.scrivi("decoder sicuro parte da " + (f.chiave ? "fotogramma intero" : "parametri")); senzaChiave = 0; if (c == null) apri(); partito = true;
            }
            int i = -1; for (int k = 0; k < 20 && vivo && i < 0; k++) { i = c.dequeueInputBuffer(10_000); svuota(); }
            if (i < 0) { Diario.scrivi("decoder sicuro occupato"); partito = false; return; }
            ByteBuffer b = c.getInputBuffer(i); b.clear();
            if (f.d.length > b.capacity()) { c.queueInputBuffer(i, 0, 0, pts, 0); return; }
            b.put(f.d); c.queueInputBuffer(i, 0, f.d.length, pts += 33_333, f.chiave ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0); entrati++; svuota();
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    private void apri() throws Exception {
        String nome = null; for (MediaCodecInfo i : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) if (!i.isEncoder() && i.isSoftwareOnly()) for (String x : i.getSupportedTypes()) if (nome == null && x.equalsIgnoreCase("video/avc")) nome = i.getName();
        c = nome == null ? MediaCodec.createDecoderByType("video/avc") : MediaCodec.createByCodecName(nome);
        MediaFormat f = MediaFormat.createVideoFormat("video/avc", 1280, 720); f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 1 << 20); if (android.os.Build.VERSION.SDK_INT >= 30) f.setInteger(MediaFormat.KEY_LOW_LATENCY, 1);
        c.configure(f, s, null, 0); c.start(); Diario.scrivi("aperto " + c.getName());
    }
    private void svuota() {
        if (c == null) return; MediaCodec.BufferInfo i = new MediaCodec.BufferInfo(); int o;
        while ((o = c.dequeueOutputBuffer(i, 0)) != MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (o >= 0) { c.releaseOutputBuffer(o, true); usciti++; }
            else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { MediaFormat f = c.getOutputFormat(); int w = f.getInteger("width"), h = f.getInteger("height"); if (f.containsKey("crop-right")) { w = f.getInteger("crop-right") - f.getInteger("crop-left") + 1; h = f.getInteger("crop-bottom") - f.getInteger("crop-top") + 1; } Diario.scrivi("video " + w + "×" + h); m.nuova(w, h); }
        }
    }
    private void libera() { if (c != null) { try { c.release(); } catch (Exception ignored) { } c = null; } }
    public void chiudi() { vivo = false; t.interrupt(); }
}
