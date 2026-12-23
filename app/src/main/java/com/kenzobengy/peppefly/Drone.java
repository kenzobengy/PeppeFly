package com.kenzobengy.peppefly;

import android.content.Context;
import dji.common.error.*;
import dji.common.flightcontroller.*;
import dji.common.model.LocationCoordinate2D;
import dji.common.realname.AppActivationState;
import dji.common.useraccount.UserAccountState;
import dji.common.util.CommonCallbacks;
import dji.sdk.base.*;
import dji.sdk.camera.VideoFeeder;
import dji.sdk.products.Aircraft;
import dji.sdk.realname.AppActivationManager;
import dji.sdk.sdkmanager.*;
import dji.sdk.useraccount.UserAccountManager;

/** Collegamento al drone e lettura dei dati. In questa versione non manda alcun comando di volo. */
public class Drone {
    static final Drone I = new Drone();
    enum Stato { FERMO, REGISTRO, REGISTRATO, RIFIUTATO }
    volatile Stato stato = Stato.FERMO;
    volatile String messaggio = "", modello = "", modo = "";
    volatile boolean radiocomando, collegato, inVolo, casa, posizione, accesso;
    volatile int batteria = -1, satelliti = -1, gps = -1, segnale = -1;
    volatile double lat, lon, casaLat, casaLon; volatile float quota, velocita, salita;
    volatile long ultimoDato, ultimaBatteria, ultimoVideo, pacchettiVideo;
    volatile VideoFeeder.VideoDataListener video;
    private final VideoFeeder.VideoDataListener ascolto = (d, n) -> { ultimoVideo = System.currentTimeMillis(); pacchettiVideo++; VideoFeeder.VideoDataListener v = video; if (v != null) try { v.onReceive(d, n); } catch (Throwable e) { Diario.scrivi("video: " + e); } };
    private BaseComponent fcVisto, batVista, linkVisto;

    void registra(Context c) {
        if (finto || stato == Stato.REGISTRO || stato == Stato.REGISTRATO) return;
        stato = Stato.REGISTRO; messaggio = "";
        new Thread(() -> {
            try {
                Diario.scrivi("registrazione, kit " + DJISDKManager.getInstance().getSDKVersion());
                DJISDKManager.getInstance().registerApp(c.getApplicationContext(), new DJISDKManager.SDKManagerCallback() {
                    @Override public void onRegister(DJIError e) {
                        if (e == DJISDKError.REGISTRATION_SUCCESS) { stato = Stato.REGISTRATO; Diario.scrivi("registrazione riuscita"); DJISDKManager.getInstance().startConnectionToProduct(); }
                        else if (stato != Stato.REGISTRATO) { stato = Stato.RIFIUTATO; messaggio = e == null ? "errore sconosciuto" : e.getDescription(); Diario.scrivi("registrazione rifiutata: " + e + " " + messaggio); }
                    }
                    @Override public void onProductDisconnect() { Diario.scrivi("scollegato"); azzera(); }
                    @Override public void onProductConnect(BaseProduct p) { Diario.scrivi("collegato: " + nome(p)); }
                    @Override public void onProductChanged(BaseProduct p) { Diario.scrivi("prodotto: " + nome(p)); }
                    @Override public void onComponentChange(BaseProduct.ComponentKey k, BaseComponent a, BaseComponent b) { Diario.scrivi("componente " + k + (b == null ? " tolto" : " presente")); }
                    @Override public void onInitProcess(DJISDKInitEvent e, int n) { Diario.scrivi("avvio " + e + " " + n); }
                    @Override public void onDatabaseDownloadProgress(long a, long b) { }
                });
            } catch (Throwable e) { stato = Stato.RIFIUTATO; messaggio = String.valueOf(e); Diario.scrivi("registrazione impossibile: " + App.traccia(e)); }
        }, "registrazione").start();
    }
    private static String nome(BaseProduct p) { try { return p == null ? "nessuno" : p.getModel() == null ? p.getClass().getSimpleName() : p.getModel().getDisplayName(); } catch (Throwable e) { return "?"; } }
    private void azzera() { collegato = radiocomando = casa = posizione = inVolo = false; batteria = satelliti = gps = segnale = -1; modello = modo = ""; ultimoDato = ultimaBatteria = 0; fcVisto = batVista = linkVisto = null; }

    /** Solo per le prove automatiche: dati finti al posto del drone. */
    boolean finto;
    /** Da chiamare circa due volte al secondo: aggancia i componenti man mano che compaiono. */
    void controlla() {
        if (finto || stato != Stato.REGISTRATO) return;
        try {
            BaseProduct p = DJISDKManager.getInstance().getProduct();
            if (!(p instanceof Aircraft)) { if (collegato || radiocomando) azzera(); return; }
            Aircraft a = (Aircraft) p;
            radiocomando = a.getRemoteController() != null && a.getRemoteController().isConnected();
            boolean ora = a.isConnected(); if (ora != collegato) Diario.scrivi(ora ? "drone presente: " + nome(a) : "drone assente");
            collegato = ora; if (ora) modello = nome(a);
            if (a.getFlightController() != null && a.getFlightController() != fcVisto) { fcVisto = a.getFlightController(); a.getFlightController().setStateCallback(this::volo); Diario.scrivi("dati di volo agganciati"); }
            if (a.getBattery() != null && a.getBattery() != batVista) { batVista = a.getBattery(); a.getBattery().setStateCallback(b -> { batteria = b.getChargeRemainingInPercent(); ultimaBatteria = System.currentTimeMillis(); }); }
            if (a.getAirLink() != null && a.getAirLink() != linkVisto) { linkVisto = a.getAirLink(); a.getAirLink().setDownlinkSignalQualityCallback(n -> segnale = n); }
            VideoFeeder v = VideoFeeder.getInstance();
            if (v != null && v.getPrimaryVideoFeed() != null && !v.getPrimaryVideoFeed().getListeners().contains(ascolto)) { v.getPrimaryVideoFeed().addVideoDataListener(ascolto); Diario.scrivi("video agganciato"); }
            AppActivationState s = AppActivationManager.getInstance().getAppActivationState(); boolean serve = s == AppActivationState.LOGIN_REQUIRED;
            if (serve != accesso) Diario.scrivi("attivazione " + s); accesso = serve;
        } catch (Throwable e) { Diario.scrivi("controllo: " + e); }
    }
    private void volo(FlightControllerState s) {
        LocationCoordinate3D q = s.getAircraftLocation();
        if (q != null) { double a = q.getLatitude(), o = q.getLongitude(); posizione = valida(a, o); if (posizione) { lat = a; lon = o; } quota = q.getAltitude(); }
        LocationCoordinate2D h = s.getHomeLocation(); casa = s.isHomeLocationSet() && h != null && valida(h.getLatitude(), h.getLongitude()); if (casa) { casaLat = h.getLatitude(); casaLon = h.getLongitude(); }
        velocita = (float) Math.hypot(s.getVelocityX(), s.getVelocityY()); salita = -s.getVelocityZ();
        satelliti = s.getSatelliteCount(); gps = s.getGPSSignalLevel() == null ? -1 : s.getGPSSignalLevel().value(); inVolo = s.isFlying(); modo = String.valueOf(s.getFlightModeString()); ultimoDato = System.currentTimeMillis();
    }
    static boolean valida(double a, double o) { return !Double.isNaN(a) && !Double.isNaN(o) && Math.abs(a) <= 90 && Math.abs(o) <= 180 && (Math.abs(a) > 1e-6 || Math.abs(o) > 1e-6); }
    /** Metri in linea d'aria dal punto casa, oppure -1 se non si può sapere. */
    double distanza() { return casa && posizione ? metri(casaLat, casaLon, lat, lon) : -1; }
    static double metri(double a1, double o1, double a2, double o2) {
        double r = Math.PI / 180, x = Math.sin((a2 - a1) * r / 2), y = Math.sin((o2 - o1) * r / 2);
        return 12742000 * Math.asin(Math.min(1, Math.sqrt(x * x + Math.cos(a1 * r) * Math.cos(a2 * r) * y * y)));
    }
    void accedi(Context c) {
        UserAccountManager.getInstance().logIntoDJIUserAccount(c, new CommonCallbacks.CompletionCallbackWith<UserAccountState>() {
            @Override public void onSuccess(UserAccountState s) { Diario.scrivi("accesso DJI: " + s); }
            @Override public void onFailure(DJIError e) { Diario.scrivi("accesso DJI non riuscito: " + (e == null ? "" : e.getDescription())); }
        });
    }
}
