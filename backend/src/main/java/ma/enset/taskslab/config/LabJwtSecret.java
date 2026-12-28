package ma.enset.taskslab.config;

public final class LabJwtSecret {
    // VULN-09 : secret JWT fictif en dur, désormais utilisé pour signer les jetons du labo.
    public static final String SECRET = "bd92909a672ecf45102c02d53e0874e558baa1d2cfc624d485577a964deb809c";

    private LabJwtSecret() {
    }
}
