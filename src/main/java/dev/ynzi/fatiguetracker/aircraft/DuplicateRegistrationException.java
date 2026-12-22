package dev.ynzi.fatiguetracker.aircraft;

/** Levée quand une immatriculation est déjà portée par un autre appareil. Traduite en 409. */
public class DuplicateRegistrationException extends RuntimeException {

    public DuplicateRegistrationException(String registration, Throwable cause) {
        super("L'immatriculation " + registration + " est déjà utilisée par un autre appareil", cause);
    }
}
