package com.example.backend.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envoi des mails (rappels US16, mot de passe oublié).
 * Le serveur SMTP vient de l'environnement (SPRING_MAIL_HOST, MailHog avec docker compose).
 * Sans serveur configuré (tests, lancement local), le mail est écrit dans les logs.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> senderProvider;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> senderProvider,
            @Value("${app.mail.from:taskflow@localhost}") String from) {
        this.senderProvider = senderProvider;
        this.from = from;
    }

    /** @return false si le serveur mail a refusé ou n'a pas répondu (l'appelant pourra réessayer). */
    public boolean send(String to, String subject, String text) {
        JavaMailSender sender = senderProvider.getIfAvailable();
        if (sender == null) {
            log.info("Mail pour {} (pas de serveur SMTP configuré) : {}\n{}", to, subject, text);
            return true;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            sender.send(message);
            log.info("Mail envoyé à {} : {}", to, subject);
            return true;
        } catch (MailException e) {
            log.warn("Échec de l'envoi du mail à {} : {}", to, e.getMessage());
            return false;
        }
    }
}
