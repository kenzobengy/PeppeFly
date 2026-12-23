package com.kenzobengy.peppefly;

import android.app.*;
import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class App extends Application {
    /** Errore di caricamento del kit DJI, se il telefono non lo accetta. */
    static Throwable erroreKit;
    @Override protected void attachBaseContext(Context c) {
        super.attachBaseContext(c);
        androidx.multidex.MultiDex.install(this);
        Thread.UncaughtExceptionHandler prima = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try (FileWriter w = new FileWriter(new File(getFilesDir(), "errore.txt"))) { w.write(Diario.testo() + "\nFilo " + t.getName() + "\n" + traccia(e)); } catch (Exception ignored) { }
            if (prima != null) prima.uncaughtException(t, e);
        });
        if (android.os.Build.SUPPORTED_ABIS[0].startsWith("x86")) { erroreKit = new UnsupportedOperationException("il kit DJI funziona solo su processori ARM"); return; }
        try { com.cySdkyc.clx.Helper.install(this); Diario.scrivi("kit DJI caricato"); }
        catch (Throwable e) { erroreKit = e; Diario.scrivi("kit DJI non caricato: " + e); }
    }
    static String traccia(Throwable e) { StringWriter s = new StringWriter(); e.printStackTrace(new PrintWriter(s)); return s.toString(); }

    /** Chiusure precedenti: anche quelle delle librerie native, che l'app da sola non può vedere. */
    static String chiusure(Context c) {
        StringBuilder b = new StringBuilder();
        File f = new File(c.getFilesDir(), "errore.txt");
        if (f.exists()) try { b.append("ULTIMO ERRORE\n").append(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)).append('\n'); } catch (Exception ignored) { }
        if (android.os.Build.VERSION.SDK_INT >= 30) try {
            for (ApplicationExitInfo i : c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null, 0, 4)) {
                b.append("chiusura ").append(new java.util.Date(i.getTimestamp())).append(" motivo ").append(i.getReason()).append(' ').append(i.getDescription()).append('\n');
                if (i.getReason() == ApplicationExitInfo.REASON_ANR || i.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE) try (InputStream in = i.getTraceInputStream()) {
                    if (in != null) { byte[] d = new byte[6000]; int n = in.read(d); if (n > 0) b.append(new String(d, 0, n, StandardCharsets.ISO_8859_1).replaceAll("[^\\x20-\\x7e\\n]+", " ")).append('\n'); }
                }
            }
        } catch (Exception ignored) { }
        return b.toString();
    }
}
