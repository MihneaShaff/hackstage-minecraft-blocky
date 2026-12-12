package ro.nibiru.events.api.analytics;

import java.util.Map;
import java.util.UUID;

/**
 * Inregistreaza ce se intampla pe server, pentru rapoartele catre branduri:
 * prezenta la evenimente, timp petrecut in zone, obiective completate etc.
 * Nume de evenimente: {@code zona.intrare}, {@code eveniment.prezenta}, {@code campanie.completa} ...
 */
public interface AnalyticsService {

    void track(String name, UUID playerId, Map<String, Object> properties);

    /** Eveniment fara jucator (ex. un show a pornit). */
    void track(String name, Map<String, Object> properties);
}
