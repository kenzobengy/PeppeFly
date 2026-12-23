package com.kenzobengy.peppefly;

import java.io.ByteArrayOutputStream;

/** Ricompone i fotogrammi interi dal flusso H.264 che arriva a pezzi dal drone. */
public class FlussoH264 {
    public interface Uscita { void fotogramma(byte[] dati, boolean chiave, boolean parametri); }
    private final Uscita u; private byte[] b = new byte[1 << 17]; private int n, cerca;
    private int inizio = -1; // inizio del NAL corrente, codice di avvio compreso
    private final ByteArrayOutputStream f = new ByteArrayOutputStream(); private boolean haImmagine, chiave, parametri;
    public FlussoH264(Uscita u) { this.u = u; }
    public void aggiungi(byte[] d, int len) {
        if (n + len > b.length) { if (n + len > 4 << 20) { azzera(); return; } b = java.util.Arrays.copyOf(b, Math.max(b.length * 2, n + len)); }
        System.arraycopy(d, 0, b, n, len); n += len;
        int i = cerca;
        for (; i + 3 < n; i++) if (b[i] == 0 && b[i + 1] == 0 && b[i + 2] == 1) {
            int s = i > 0 && b[i - 1] == 0 ? i - 1 : i;
            if (inizio >= 0) nal(inizio, s);
            inizio = s; i += 2;
        }
        cerca = Math.min(i, Math.max(0, n - 3));
        if (inizio > 0) { System.arraycopy(b, inizio, b, 0, n - inizio); n -= inizio; cerca = Math.max(cerca - inizio, 4); inizio = 0; }
        else if (inizio < 0 && n > 3) { System.arraycopy(b, n - 3, b, 0, 3); n = 3; cerca = 0; }
    }
    private void nal(int da, int a) {
        int h = da; while (b[h] == 0) h++; h++; if (h >= a) return;
        int t = b[h] & 31; boolean immagine = t == 1 || t == 5, primo = immagine && h + 1 < a && (b[h + 1] & 0x80) != 0;
        if (haImmagine && (primo || t == 6 || t == 7 || t == 8 || t == 9)) chiudi();
        f.write(b, da, a - da); if (immagine) haImmagine = true; if (t == 5) chiave = true; if (t == 7) parametri = true;
    }
    private void chiudi() { u.fotogramma(f.toByteArray(), chiave, parametri); f.reset(); haImmagine = chiave = parametri = false; }
    public void azzera() { n = cerca = 0; inizio = -1; f.reset(); haImmagine = chiave = parametri = false; }
}
