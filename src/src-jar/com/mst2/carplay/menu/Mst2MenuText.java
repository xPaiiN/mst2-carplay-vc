/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.menu;

// Generated from src-lang/strings.csv.
final class Mst2MenuText {
    static final String[] LANGUAGES = {"de", "en"};
    private static final String[][] TEXTS = {
        {"settings", "CarPlay Einstellungen", "CarPlay settings"},
        {"info", "System & Informationen", "System & Information"},
        {"connected", "iPhone verbunden", "iPhone connected"},
        {"offline", "Kein Gerät verbunden", "No device connected"},
        {"cluster", "Darstellung Kombiinstrument", "Instrument cluster"},
        {"display", "Darstellung Hauptdisplay", "Main display"},
        {"light", "Ambientelicht", "Ambient light"},
        {"manage", "Einstellungen verwalten", "Manage settings"},
        {"back", "Zurück", "Back"},
        {"h.media", "Medien", "Media"},
        {"media", "Medien Infos im Kombi anzeigen", "Show media info on cluster"},
        {"cover", "Albumcover", "Album cover"},
        {"time", "Wiedergabezeit (belegt 4. Zeile)", "Playback time (uses line 4)"},
        {"shuffle", "Shuffle-Anzeige", "Shuffle status"},
        {"h.phone", "Telefon", "Phone"},
        {"phone", "Erweiterte Telefon-Unterstützung", "Extended phone support"},
        {"phone.next", "Gilt ab der nächsten CarPlay-Verbindung", "Applies on the next CarPlay connection"},
        {"h.picture", "CarPlay Bild", "CarPlay picture"},
        {"scale", "CarPlay Display Skalierung", "CarPlay display scaling"},
        {"resolution", "Display Auflösung", "Display resolution"},
        {"h.show", "CarPlay Anzeigen", "CarPlay information"},
        {"audiobox", "Medien Infos anzeigen", "Show media info"},
        {"names", "CarPlay Gerätenamen im Menü anzeigen", "Show CarPlay device names in menu"},
        {"h.system", "System Anzeigen", "System"},
        {"park", "CarPlay-Blackscreen bei Einparkhilfe ausblenden", "Hide CarPlay PDC blackscreen"},
        {"ambient", "Ambientelicht aus Coverfarbe", "Ambient light from cover-art color"},
        {"green", "Grün während Telefonaten", "Green color during calls"},
        {"save", "Aktuelle Farbe speichern", "Save current color"},
        {"save.sure", "Coverfarbe speichern? Erneut tippen", "Save cover color? Tap again"},
        {"sure", "Erneut tippen zum Bestätigen", "Tap again to confirm"},
        {"color.now", "Aktuelle Farbe", "Current color"},
        {"color.saved", "Gespeicherte Farbe", "Saved color"},
        {"save.ok", "Farbe gespeichert", "Color saved"},
        {"save.same", "Diese Farbe ist schon gespeichert", "This color is already saved"},
        {"save.call", "Während eines Anrufs nicht möglich", "Not possible during a call"},
        {"save.wait", "Farbe wechselt gerade - bitte erneut", "Color is changing - try again"},
        {"save.fail", "Farbe konnte nicht gespeichert werden", "Color could not be saved"},
        {"reset", "Auf Standard zurücksetzen", "Restore defaults"},
        {"reset.ok", "Einstellungen zurückgesetzt", "Settings restored"},
        {"reset.scope", "Gilt nur für die CarPlay VC Einstellungen", "Only affects CarPlay VC settings"},
        {"unsaved", "Nicht gespeichert - gilt bis zum Neustart", "Not saved - valid until the restart"},
        {"version", "Version", "Version"},
        {"diag", "Diagnose", "Diagnostics"},
        {"unit", "Gerätetyp", "Unit type"},
        {"hmi", "HMI Version", "HMI version"},
        {"fw", "FW Version", "FW version"},
        {"language", "Menüsprache", "Menu language"},
        {"language.name", "Deutsch", "English"},
        {"features", "Verfügbare Funktionen", "Available features"},
        {"on", "An", "On"},
        {"off", "Aus", "Off"},
        {"logs", "Logs sammeln", "Collect logs"},
        {"logs.run", "Logs werden gesammelt - bitte warten", "Collecting logs - please wait"},
        {"logs.ok", "Logs auf der SD-Karte gespeichert", "Logs saved to the SD card"},
        {"logs.nosd", "Keine SD-Karte mit dem Patch gefunden", "No SD card with the patch found"},
        {"logs.fail", "Logs unvollständig oder abgebrochen", "Logs incomplete or stopped"},
        {"logs.private", "Enthält persönliche Daten", "Contains personal data"},
        {"phone.info", "Anrufdauer, Anrufliste, Akkustand, Stumm & Halten", "Call duration, call list, battery state, mute & hold"},
        {"scale.enabled", "Skalierung aktivieren", "Enable display scaling"},
        {"zoom", "Smart Display Zoom (iOS 26+)", "Smart Display Zoom (iOS 26+)"},
        {"share", "Ziel an Werksnavi senden", "Share to External Maps"},
        {"yes", "Verfügbar", "Available"},
        {"na", "Nicht verfügbar", "Not available"},
        {"na.short", "N/A", "N/A"},
        {"park.info", "Verhindert das Sperren von CarPlay bei der vorderen PDC", "Disables blocking the CarPlay screen for Front PDC"},
        {"h.unit", "System", "System"},
        {"h.info", "Informationen", "Information"},
        {"debug", "Debug-Modus", "Debug Mode"},
        {"debug.info", "Gilt nach wenigen Sekunden", "Applies after a few seconds"},
        {"f.media", "Medien Infos im Kombi anzeigen", "Show media info on cluster"},
        {"f.audiobox", "Medien Infos im Hauptdisplay anzeigen", "Show media info on main display"},
        {"f.names", "iPhone-Namen in der Geräteliste", "iPhone names in device list"}
    };

    private Mst2MenuText() {
    }

    // Index of the language of a HMI locale like "de_DE"; English when there is no text for it.
    static int language(String locale) {
        int english = 0;
        for (int i = 0; i < LANGUAGES.length; i++) {
            if (locale != null && locale.toLowerCase().startsWith(LANGUAGES[i])) {
                return i;
            }
            if ("en".equals(LANGUAGES[i])) {
                english = i;
            }
        }
        return english;
    }

    static String get(String key, int language) {
        for (int i = 0; i < TEXTS.length; i++) {
            if (TEXTS[i][0].equals(key)) {
                return TEXTS[i][language + 1];
            }
        }
        return key;
    }
}
