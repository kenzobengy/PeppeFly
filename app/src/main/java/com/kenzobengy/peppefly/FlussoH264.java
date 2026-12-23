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
    /** Larghezza e altezza scritte nei parametri del flusso, oppure null. */
    public static int[] misura(byte[] d) {
        for (int i = 0; i + 4 < d.length; i++) if (d[i] == 0 && d[i + 1] == 0 && d[i + 2] == 1 && (d[i + 3] & 31) == 7) try {
            byte[] r = new byte[Math.min(200, d.length - i - 4)]; int n = 0, z = 0;
            for (int k = i + 4; k < d.length && n < r.length; k++) { if (z >= 2 && d[k] == 3) { z = 0; continue; } if (z >= 2 && d[k] == 1) break; z = d[k] == 0 ? z + 1 : 0; r[n++] = d[k]; }
            Bit b = new Bit(r); int profilo = b.u(8); b.u(16); b.ue(); int cr = 1;
            if (profilo == 100 || profilo == 110 || profilo == 122 || profilo == 244) { cr = b.ue(); if (cr == 3) b.u(1); b.ue(); b.ue(); b.u(1); if (b.u(1) == 1) for (int k = 0; k < (cr == 3 ? 12 : 8); k++) if (b.u(1) == 1) { int l = 8, s = 8; for (int j = 0; j < (k < 6 ? 16 : 64); j++) { if (s != 0) s = (l + b.se() + 256) % 256; if (s != 0) l = s; } } }
            b.ue(); int poc = b.ue(); if (poc == 0) b.ue(); else if (poc == 1) { b.u(1); b.se(); b.se(); int c = b.ue(); for (int k = 0; k < c; k++) b.se(); }
            b.ue(); b.u(1); int w = (b.ue() + 1) * 16, h = b.ue() + 1, solo = b.u(1); h *= 16 * (2 - solo); if (solo == 0) b.u(1); b.u(1);
            if (b.u(1) == 1) { int x = b.ue() + b.ue(), y = b.ue() + b.ue(); w -= x * 2; h -= y * 2 * (2 - solo); }
            return new int[]{w, h};
        } catch (RuntimeException e) { return null; }
        return null;
    }
    private static class Bit { final byte[] d; int p; Bit(byte[] d) { this.d = d; } int u(int n) { int v = 0; while (n-- > 0) { v = v << 1 | (d[p >> 3] >> (7 - (p & 7)) & 1); p++; } return v; } int ue() { int z = 0; while (u(1) == 0) if (++z > 31) throw new IllegalStateException(); return (1 << z) - 1 + u(z); } int se() { int v = ue(); return (v & 1) == 1 ? (v + 1) / 2 : -v / 2; } }
    public void azzera() { n = cerca = 0; inizio = -1; f.reset(); haImmagine = chiave = parametri = false; }
}
