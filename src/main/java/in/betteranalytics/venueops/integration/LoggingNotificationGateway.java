package in.betteranalytics.venueops.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stand-in: logs and remembers the last 500 messages (tests assert on {@link #sent()}). */
@Component
public class LoggingNotificationGateway implements NotificationGateway {
    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationGateway.class);
    private final List<Notification> sent = Collections.synchronizedList(new ArrayList<>());

    @Override
    public void send(Notification n) {
        log.info("[notify:{}] to={} template={} params={}", n.channel(), n.to(), n.template(), n.params());
        sent.add(n);
        if (sent.size() > 500) sent.remove(0);
    }

    public List<Notification> sent() {
        return List.copyOf(sent);
    }
}
