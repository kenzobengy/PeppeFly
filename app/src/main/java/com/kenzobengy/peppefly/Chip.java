package com.kenzobengy.peppefly;

import dji.sdk.codec.DJICodecManager;

/** Decodifica con il chip del telefono, gestita dal kit DJI. */
class Chip {
    private final DJICodecManager m;
    Chip(android.content.Context c, android.graphics.SurfaceTexture t, int w, int h) { m = new DJICodecManager(c, t, w, h); }
    void dati(byte[] d, int n) { m.sendDataToDecoder(d, n); }
    void misura(int w, int h) { m.onSurfaceSizeChanged(w, h, 0); }
    int larghezza() { Integer n = m.getVideoWidth(); return n == null ? 0 : n; }
    int altezza() { Integer n = m.getVideoHeight(); return n == null ? 0 : n; }
    void chiudi() { m.cleanSurface(); m.destroyCodec(); }
}
