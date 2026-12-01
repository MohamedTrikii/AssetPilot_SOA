package com.assetpilot.notification.service;

import com.assetpilot.notification.model.NotificationPreferenceEntity;
import com.assetpilot.notification.repository.NotificationPreferenceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

/**
 * Préférences de notification par destinataire (US-072).
 * <p>
 * Sans préférence enregistrée : notification dans l'application pour tous ; email activé seulement pour
 * le service IT, vers l'adresse {@code assetpilot.mail.it-service-address} si elle est configurée.
 */
@Service
public class PreferenceService {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    static final int MAX_EMAIL_LENGTH = 254;

    private final NotificationPreferenceRepository repository;
    private final String itServiceAddress;

    public PreferenceService(NotificationPreferenceRepository repository,
                             @Value("${assetpilot.mail.it-service-address:}") String itServiceAddress) {
        this.repository = repository;
        this.itServiceAddress = itServiceAddress == null || itServiceAddress.isBlank() ? null : itServiceAddress.trim();
    }

    @Transactional(readOnly = true)
    public RecipientPreferences get(String recipient) {
        NotificationService.requireRecipient(recipient);
        return repository.findById(recipient)
                .map(p -> new RecipientPreferences(recipient, p.isInApp(), p.isEmail(), p.getEmailAddress()))
                .orElseGet(() -> defaults(recipient));
    }

    /**
     * Enregistre les préférences. Une adresse vide garde l'adresse par défaut du service IT ; activer l'email
     * sans aucune adresse connue est refusé.
     */
    @Transactional
    public RecipientPreferences update(String recipient, boolean inApp, boolean email, String emailAddress) {
        NotificationService.requireRecipient(recipient);
        String address = emailAddress == null || emailAddress.isBlank() ? null : emailAddress.trim();
        if (address != null && (address.length() > MAX_EMAIL_LENGTH || !EMAIL.matcher(address).matches())) {
            throw NotificationException.invalidArgument("email_address invalide : " + address);
        }
        if (address == null && Recipients.IT_SERVICE.equals(recipient)) {
            address = itServiceAddress;
        }
        if (email && address == null) {
            throw NotificationException.invalidArgument("email_address est obligatoire pour recevoir les emails");
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        String finalAddress = address;
        repository.findById(recipient).ifPresentOrElse(
                p -> p.update(inApp, email, finalAddress, now),
                () -> repository.save(new NotificationPreferenceEntity(recipient, inApp, email, finalAddress, now)));
        return new RecipientPreferences(recipient, inApp, email, finalAddress);
    }

    private RecipientPreferences defaults(String recipient) {
        boolean it = Recipients.IT_SERVICE.equals(recipient);
        return new RecipientPreferences(recipient, true, it && itServiceAddress != null, it ? itServiceAddress : null);
    }
}
