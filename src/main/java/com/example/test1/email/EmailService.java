package com.example.test1.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String senderEmail;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username}") String senderEmail
    ) {
        this.mailSender = mailSender;
        this.senderEmail = senderEmail;
    }

    public void sendEmail(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderEmail);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }

    // For account signup verification; unchanged six-digit signup workflow.
    public void sendVerificationCode(String email, String code) {
        sendEmail(
                email,
                "DAWAKOM - Email Verification",
                "Your DAWAKOM verification code is: " + code
                        + "\n\nThis code expires in 10 minutes."
                        + "\n\nIf you did not request this code, ignore this email."
        );
    }

    // For forgot-password only, not for activating newly registered accounts.
    public void sendPasswordResetCode(String email, String code) {
        log.info("DAWAKOM_RESET_MAIL: sending reset message via SMTP");

        try {
            sendEmail(
                    email,
                    "DAWAKOM - Password Reset Code",
                    "Your password reset code is: " + code
                            + "\n\nThis code expires in 10 minutes."
                            + "\n\nIf you did not request a password reset, ignore this email."
            );
            log.info("DAWAKOM_RESET_MAIL: SMTP call completed without exception");
        } catch (MailException exception) {
            log.error("DAWAKOM_RESET_MAIL: SMTP send failed", exception);
            throw exception;
        }
    }
}
