package com.nightmarenight;

/** Protective / guardian figures from folklore. The wheel picks one to fight for the players. */
public enum Saviour {
    EL_SILBON("El Silbón", "Venezuelan Llanos legend: a whistling ghost who carries a sack of bones."),
    KITSUNE("Kitsune of Inari", "Japanese fox spirits, messengers of the god Inari."),
    DOMOVOI("Domovoi", "Slavic household spirit that guards the home and its people."),
    SHISA("Shisa", "Okinawan lion-dog guardians that ward off evil spirits."),
    GARUDA("Garuda", "Hindu and Buddhist divine bird, sworn enemy of serpents.");

    private final String display;
    private final String lore;

    Saviour(String display, String lore) {
        this.display = display;
        this.lore = lore;
    }

    public String display() { return display; }
    public String lore() { return lore; }
}
