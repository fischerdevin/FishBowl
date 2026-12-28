package com.fishbowl.spending;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** Keeps the emails that would have been sent. */
class TestInbox extends JavaMailSenderImpl {

    private static final Pattern TOKEN = Pattern.compile("#token=([\\w-]{43})\\s");

    final List<SimpleMailMessage> messages = new CopyOnWriteArrayList<>();
    volatile boolean broken;

    @Override
    public void send(SimpleMailMessage... emails) {
        if (broken) {
            throw new MailSendException("The mail server is down");
        }
        messages.addAll(List.of(emails));
    }

    void clear() {
        messages.clear();
        broken = false;
    }

    List<SimpleMailMessage> to(String address) {
        return messages.stream().filter(message -> address.equals(message.getTo()[0])).toList();
    }

    /** The token in the latest email to an address. */
    String token(String address) {
        Matcher matcher = TOKEN.matcher(to(address).getLast().getText());
        if (!matcher.find()) {
            throw new AssertionError("The latest email to " + address + " has no link");
        }
        return matcher.group(1);
    }

    @TestConfiguration
    static class Config {

        @Bean
        TestInbox testInbox() {
            return new TestInbox();
        }

        /** Background emails arrive before the response does, so tests needn't wait for them. */
        @Bean
        TaskExecutor applicationTaskExecutor() {
            return new SyncTaskExecutor();
        }
    }
}
