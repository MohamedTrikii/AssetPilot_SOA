package com.assetpilot.notification.service;

/**
 * Préférences effectives d'un destinataire (US-072).
 *
 * @param inApp        notification enregistrée et affichée dans la cloche
 * @param email        copie envoyée par email
 * @param emailAddress adresse de réception, {@code null} si inconnue (aucun email n'est alors envoyé)
 */
public record RecipientPreferences(String recipient, boolean inApp, boolean email, String emailAddress) {

    /** Un email part seulement si le canal est activé et qu'une adresse est connue. */
    public boolean sendsEmail() {
        return email && emailAddress != null && !emailAddress.isBlank();
    }
}
