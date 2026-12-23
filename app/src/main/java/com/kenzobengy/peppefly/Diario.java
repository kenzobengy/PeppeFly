package com.kenzobengy.peppefly;

import java.text.SimpleDateFormat;
import java.util.*;

/** Ultimi eventi, da copiare con "Copia dettagli". Resta sul telefono. */
public class Diario {
    private static final ArrayDeque<String> R = new ArrayDeque<>();
    private static String ultimo = ""; private static int volte;
    public static synchronized void scrivi(String s) {
        if (s.equals(ultimo)) { volte++; return; }
        if (volte > 0) R.add("   (altre " + volte + " volte)");
        volte = 0; ultimo = s;
        R.add(new SimpleDateFormat("HH:mm:ss.SSS", Locale.ITALY).format(new Date()) + " " + s);
        while (R.size() > 150) R.poll();
        android.util.Log.i("PEPPEFLY", s);
    }
    public static synchronized String testo() {
        StringBuilder b = new StringBuilder(); for (String s : R) b.append(s).append('\n');
        if (volte > 0) b.append("   (altre ").append(volte).append(" volte)\n");
        return b.toString();
    }
}
