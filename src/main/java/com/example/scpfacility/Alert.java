package com.example.scpfacility;

/** The alert levels of the facility, as on its website. */
public enum Alert {
    GREEN, YELLOW, ORANGE, RED, LOCKDOWN, EVAC;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
