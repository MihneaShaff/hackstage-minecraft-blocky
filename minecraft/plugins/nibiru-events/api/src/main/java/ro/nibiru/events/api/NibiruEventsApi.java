package ro.nibiru.events.api;

import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.api.brand.BrandService;
import ro.nibiru.events.api.campaign.CampaignService;
import ro.nibiru.events.api.event.EventService;
import ro.nibiru.events.api.fixture.FixtureService;
import ro.nibiru.events.api.fx.EffectService;
import ro.nibiru.events.api.music.MusicService;
import ro.nibiru.events.api.screen.ScreenBoard;
import ro.nibiru.events.api.show.ShowService;
import ro.nibiru.events.api.zone.ZoneService;

/**
 * Punctul de intrare in core-ul Nibiru. Alte pluginuri (minigame-uri de brand,
 * integrari) il obtin cu {@link NibiruEvents#api()} si lucreaza doar cu aceste interfete.
 */
public interface NibiruEventsApi {

    /** Evenimente programate: concerte, anunturi de artist, activari de brand. */
    EventService events();

    /** Motorul de show-uri: timeline-uri de cue-uri sincronizate pe ceas. */
    ShowService shows();

    /** Registrul de efecte speciale (flacari, fum, artificii, flash). */
    EffectService effects();

    /** Echipamentele de scena: flacari, artificii, CO2, lasere, lumini (docs/STAGE-FX.md). */
    FixtureService fixtures();

    /** Piesele (tempo, sectiuni) pe care se sincronizeaza show-urile (docs/MUSIC-SYNC.md). */
    MusicService music();

    /** Zone si ancore (puncte numite din harta unde se intampla lucruri). */
    ZoneService zones();

    /** Brandurile partenere. */
    BrandService brands();

    /** Campaniile brandurilor: obiective, progres, recompense. */
    CampaignService campaigns();

    /** Masuratori pentru rapoartele catre branduri. */
    AnalyticsService analytics();

    /** Ecranele LED, pentru pluginuri care deseneaza singure (scorul unui joc, de exemplu). */
    default ScreenBoard screens() {
        return ScreenBoard.NONE;
    }
}
