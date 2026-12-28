package com.fishbowl.spending.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends every email the app sends, through the SMTP server in {@code spring.mail}. */
@Component
public class EmailSender {

    private final JavaMailSender mail;
    private final String from;

    EmailSender(JavaMailSender mail, @Value("${fishbowl.mail-from}") String from) {
        this.mail = mail;
        this.from = from;
    }

    /** @throws org.springframework.mail.MailException if the server didn't accept it */
    public void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mail.send(message);
    }
}
