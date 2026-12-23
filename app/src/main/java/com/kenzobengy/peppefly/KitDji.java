package com.kenzobengy.peppefly;

import android.content.Context;
import com.kenzobengy.peppefly.Drone.Stato;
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

/** Tutte le chiamate al kit DJI. In questa versione legge soltanto: nessun comando di volo. */
class KitDji {
    private static final Drone D = Drone.I;
    private static final VideoFeeder.VideoDataListener ASCOLTO = D::arrivoVideo;
    private static BaseComponent fcVisto, batVista, linkVisto;
    private static void azzera() { D.azzera(); fcVisto = batVista = linkVisto = null; }

    static void registra(Context c) {
        new Thread(() -> {
            try {
                Diario.scrivi("registrazione, kit " + DJISDKManager.getInstance().getSDKVersion());
                DJISDKManager.getInstance().registerApp(c.getApplicationContext(), new DJISDKManager.SDKManagerCallback() {
                    @Override public void onRegister(DJIError e) {
                        if (e == DJISDKError.REGISTRATION_SUCCESS) { D.stato = Stato.REGISTRATO; Diario.scrivi("registrazione riuscita"); DJISDKManager.getInstance().startConnectionToProduct(); }
                        else if (D.stato != Stato.REGISTRATO) { D.stato = Stato.RIFIUTATO; D.messaggio = e == null ? "errore sconosciuto" : e.getDescription(); Diario.scrivi("registrazione rifiutata: " + e + " " + D.messaggio); }
                    }
                    @Override public void onProductDisconnect() { Diario.scrivi("scollegato"); azzera(); }
                    @Override public void onProductConnect(BaseProduct p) { Diario.scrivi("collegato: " + nome(p)); }
                    @Override public void onProductChanged(BaseProduct p) { Diario.scrivi("prodotto: " + nome(p)); }
                    @Override public void onComponentChange(BaseProduct.ComponentKey k, BaseComponent a, BaseComponent b) { Diario.scrivi("componente " + k + (b == null ? " tolto" : " presente")); }
                    @Override public void onInitProcess(DJISDKInitEvent e, int n) { Diario.scrivi("avvio " + e + " " + n); }
                    @Override public void onDatabaseDownloadProgress(long a, long b) { }
                });
            } catch (Throwable e) { D.stato = Stato.RIFIUTATO; D.messaggio = String.valueOf(e); Diario.scrivi("registrazione impossibile: " + App.traccia(e)); }
        }, "registrazione").start();
    }
    private static String nome(BaseProduct p) { try { return p == null ? "nessuno" : p.getModel() == null ? p.getClass().getSimpleName() : p.getModel().getDisplayName(); } catch (Throwable e) { return "?"; } }
    /** Da chiamare circa due volte al secondo: aggancia i componenti man mano che compaiono. */
    static void controlla() {
        try {
            BaseProduct p = DJISDKManager.getInstance().getProduct();
            if (!(p instanceof Aircraft)) { if (D.collegato || D.radiocomando) azzera(); return; }
            Aircraft a = (Aircraft) p;
            D.radiocomando = a.getRemoteController() != null && a.getRemoteController().isConnected();
            boolean ora = a.isConnected(); if (ora != D.collegato) Diario.scrivi(ora ? "drone presente: " + nome(a) : "drone assente");
            D.collegato = ora; if (ora) D.modello = nome(a);
            if (a.getFlightController() != null && a.getFlightController() != fcVisto) { fcVisto = a.getFlightController(); a.getFlightController().setStateCallback(KitDji::volo); Diario.scrivi("dati di volo agganciati"); }
            if (a.getBattery() != null && a.getBattery() != batVista) { batVista = a.getBattery(); a.getBattery().setStateCallback(b -> { D.batteria = b.getChargeRemainingInPercent(); D.ultimaBatteria = System.currentTimeMillis(); }); }
            if (a.getAirLink() != null && a.getAirLink() != linkVisto) { linkVisto = a.getAirLink(); a.getAirLink().setDownlinkSignalQualityCallback(n -> D.segnale = n); }
            VideoFeeder v = VideoFeeder.getInstance();
            if (v != null && v.getPrimaryVideoFeed() != null && !v.getPrimaryVideoFeed().getListeners().contains(ASCOLTO)) { v.getPrimaryVideoFeed().addVideoDataListener(ASCOLTO); Diario.scrivi("video agganciato"); }
            AppActivationState s = AppActivationManager.getInstance().getAppActivationState(); boolean serve = s == AppActivationState.LOGIN_REQUIRED;
            if (serve != D.accesso) Diario.scrivi("attivazione " + s); D.accesso = serve;
        } catch (Throwable e) { Diario.scrivi("controllo: " + e); }
    }
    private static void volo(FlightControllerState s) {
        LocationCoordinate3D q = s.getAircraftLocation();
        if (q != null) { double a = q.getLatitude(), o = q.getLongitude(); D.posizione = Drone.valida(a, o); if (D.posizione) { D.lat = a; D.lon = o; } D.quota = q.getAltitude(); }
        LocationCoordinate2D h = s.getHomeLocation(); D.casa = s.isHomeLocationSet() && h != null && Drone.valida(h.getLatitude(), h.getLongitude()); if (D.casa) { D.casaLat = h.getLatitude(); D.casaLon = h.getLongitude(); }
        D.velocita = (float) Math.hypot(s.getVelocityX(), s.getVelocityY()); D.salita = -s.getVelocityZ();
        D.satelliti = s.getSatelliteCount(); D.gps = s.getGPSSignalLevel() == null ? -1 : s.getGPSSignalLevel().value(); D.inVolo = s.isFlying(); D.modo = String.valueOf(s.getFlightModeString()); D.ultimoDato = System.currentTimeMillis();
    }
    static void accedi(Context c) {
        UserAccountManager.getInstance().logIntoDJIUserAccount(c, new CommonCallbacks.CompletionCallbackWith<UserAccountState>() {
            @Override public void onSuccess(UserAccountState s) { Diario.scrivi("accesso DJI: " + s); }
            @Override public void onFailure(DJIError e) { Diario.scrivi("accesso DJI non riuscito: " + (e == null ? "" : e.getDescription())); }
        });
    }
}
