package com.gvp.marifariyaad.service;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;

class EmailServiceTest {

    @Test
    void sendOtpEmail_returnsTrueWhenConsoleFallbackIsEnabled() {
        JavaMailSender mailSender = Mockito.mock(JavaMailSender.class);
        Mockito.doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        EmailService emailService = new EmailService(mailSender);
        ReflectionTestUtils.setField(emailService, "allowConsoleFallback", true);

        assertTrue(emailService.sendOtpEmail("user@example.com", "Test subject", "123456", "registration"));
    }

    @Test
    void sendOtpEmail_returnsFalseWhenFallbackIsDisabled() {
        JavaMailSender mailSender = Mockito.mock(JavaMailSender.class);
        Mockito.doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        EmailService emailService = new EmailService(mailSender);
        ReflectionTestUtils.setField(emailService, "allowConsoleFallback", false);

        assertFalse(emailService.sendOtpEmail("user@example.com", "Test subject", "123456", "registration"));
    }
}
