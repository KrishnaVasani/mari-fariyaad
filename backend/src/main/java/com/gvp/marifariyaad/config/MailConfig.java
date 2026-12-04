package com.gvp.marifariyaad.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import jakarta.annotation.PostConstruct;
import java.util.Properties;

/**
 * SMTP configuration is intentionally driven by environment variables so we do
 * not bake real credentials into the source tree. Local development can still
 * be tested by enabling the OTP console fallback, but production should always
 * provide MAIL_HOST / MAIL_PORT / MAIL_USERNAME / MAIL_PASSWORD explicitly.
 */
@Configuration
@Slf4j
public class MailConfig {

    @Value("${spring.mail.host:${MAIL_HOST:smtp.gmail.com}}")
    private String host;

    @Value("${spring.mail.port:${MAIL_PORT:587}}")
    private int port;

    @Value("${spring.mail.username:${MAIL_USERNAME:}}")
    private String username;

    @Value("${spring.mail.password:${MAIL_PASSWORD:}}")
    private String password;

    @PostConstruct
    public void warnIfNotConfigured() {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            log.warn("=================================================================");
            log.warn(" MAIL_USERNAME / MAIL_PASSWORD (or spring.mail.username / password) are NOT set.");
            log.warn(" Registration and Forgot-Password OTP emails will FAIL to send.");
            log.warn(" Provide a real Gmail App Password (https://myaccount.google.com/apppasswords).");
            log.warn("=================================================================");
        } else {
            log.info("Mail sender configured for SMTP user: {}", username);
        }
    }

    @Bean
    public JavaMailSender javaMailSender() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(host == null ? null : host.trim());
        mailSender.setPort(port);
        mailSender.setUsername(username == null ? null : username.trim());
        // Google shows App Passwords in four 4-character groups ("abcd efgh ijkl mnop").
        // Pasting that verbatim (or with a stray trailing space/newline from a .env
        // file) is the single most common cause of "Authentication failed", so strip
        // ALL whitespace rather than just trimming the ends.
        mailSender.setPassword(password == null ? null : password.replaceAll("\\s", ""));

        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.ssl.trust", "smtp.gmail.com");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        return mailSender;
    }
}
