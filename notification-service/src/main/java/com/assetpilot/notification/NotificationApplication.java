package com.assetpilot.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Notification Service : consomme les événements métier de RabbitMQ, enregistre les notifications
 * des employés et du service IT, et les expose en gRPC (consultation et flux temps réel).
 */
@SpringBootApplication
public class NotificationApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationApplication.class, args);
    }
}
