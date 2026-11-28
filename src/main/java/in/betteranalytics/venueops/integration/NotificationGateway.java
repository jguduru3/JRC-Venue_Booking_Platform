package in.betteranalytics.venueops.integration;

/**
 * Port for WhatsApp Business (Meta Cloud API / BSP), SMS (DLT-registered) and email.
 * Swap the bean for a real adapter per environment; business code never changes.
 */
public interface NotificationGateway {
    void send(Notification notification);
}
