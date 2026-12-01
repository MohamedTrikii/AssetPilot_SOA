package com.assetpilot.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Copie des notifications par email (US-072), activée par {@code assetpilot.mail.enabled=true}
 * (Docker Compose, serveur SMTP MailHog). Un échec d'envoi est journalisé et ne fait jamais échouer
 * le traitement de l'événement : la notification dans l'application reste la référence.
 */
@Component
public class EmailNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailNotifier.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean enabled;
    private final String from;

    public EmailNotifier(ObjectProvider<JavaMailSender> mailSender,
                         @Value("${assetpilot.mail.enabled:false}") boolean enabled,
                         @Value("${assetpilot.mail.from:notifications@assetpilot.local}") String from) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    /** @return {@code true} si l'email a été remis au serveur SMTP */
    public boolean send(String to, NotificationDraft draft) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!enabled || sender == null) {
            log.debug("Email désactivé : « {} » non envoyé à {}", draft.title(), to);
            return false;
        }
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(to);
        mail.setSubject("[AssetPilot] " + draft.title());
        mail.setText(draft.message() + (draft.assetId() == null ? "" : "\n\nÉquipement : " + draft.assetId())
                + "\n\n— AssetPilot, notifications automatiques");
        try {
            sender.send(mail);
            log.info("Email « {} » envoyé à {}", draft.title(), to);
            return true;
        } catch (MailException e) {
            log.warn("Échec de l'envoi de l'email « {} » à {} : {}", draft.title(), to, e.getMessage());
            return false;
        }
    }
}
