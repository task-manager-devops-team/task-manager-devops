package com.example.backend.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Test UNITAIRE (bas de la pyramide) : pas de contexte Spring, pas de base,
 * pas de serveur SMTP. Les dependances sont remplacees par des mocks Mockito.
 */
class MailServiceTest {

    private ObjectProvider<JavaMailSender> provider;
    private JavaMailSender sender;
    private MailService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        provider = mock(ObjectProvider.class);
        sender = mock(JavaMailSender.class);
        service = new MailService(provider, "taskflow@test.com");
    }

    @Test
    void sansServeurSmtpLeMailEstSeulementJournalise() {
        when(provider.getIfAvailable()).thenReturn(null);

        boolean envoye = service.send("sara@test.com", "Sujet", "Texte");

        assertThat(envoye).isTrue();
        verifyNoInteractions(sender);
    }

    @Test
    void avecServeurSmtpLeMessageEstConstruitEtEnvoye() {
        when(provider.getIfAvailable()).thenReturn(sender);

        boolean envoye = service.send("sara@test.com", "Rappel", "Votre tache arrive a echeance");

        assertThat(envoye).isTrue();
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getFrom()).isEqualTo("taskflow@test.com");
        assertThat(message.getTo()).containsExactly("sara@test.com");
        assertThat(message.getSubject()).isEqualTo("Rappel");
        assertThat(message.getText()).isEqualTo("Votre tache arrive a echeance");
    }

    @Test
    void siLeServeurRefuseLEnvoiRetourneFalse() {
        when(provider.getIfAvailable()).thenReturn(sender);
        doThrow(new MailSendException("SMTP indisponible")).when(sender).send(any(SimpleMailMessage.class));

        boolean envoye = service.send("sara@test.com", "Rappel", "Texte");

        assertThat(envoye).isFalse();
    }
}