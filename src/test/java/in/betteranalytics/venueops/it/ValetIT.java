package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ValetIT extends IntegrationTest {

    @Test
    void keyToQrToGuestRequestToHandover() throws Exception {
        TestTenant t = newTenant("valet", TenantPlan.PROFESSIONAL);
        String desk = token(t, "VALET");
        JsonNode ticket = created("/api/valet/tickets", desk, Map.of("car", "White Innova", "plate", "ts09ek4471", "zone", "A-12"));
        String token = ticket.get("token").asText();
        assertThat(token).matches("[A-Z0-9]{1,4}-1");
        assertThat(ticket.get("plate").asText()).isEqualTo("TS09EK4471");

        // guest uses the public QR page (no login)
        JsonNode guest = call(HttpMethod.GET, "/api/public/" + t.slug() + "/valet/" + token, null, null, 200);
        assertThat(guest.get("status").asText()).isEqualTo("PARKED");
        assertThat(call(HttpMethod.POST, "/api/public/" + t.slug() + "/valet/" + token + "/request", null, Map.of("gate", "Gate 1"), 200)
                .get("status").asText()).isEqualTo("REQUESTED");
        call(HttpMethod.GET, "/api/public/no-such-venue/valet/" + token, null, null, 404);

        assertThat(get("/api/valet/board", desk).get("waiting").asInt()).isEqualTo(1);
        call(HttpMethod.POST, "/api/valet/tickets/" + token + "/advance", desk, null, 409);
        post("/api/valet/tickets/" + token + "/assign", desk, Map.of("driver", "Imran"));
        clock.advance(Duration.ofMinutes(3));
        post("/api/valet/tickets/" + token + "/advance", desk, null);
        post("/api/valet/tickets/" + token + "/advance", desk, null);
        clock.advance(Duration.ofMinutes(3));
        JsonNode done = post("/api/valet/tickets/" + token + "/advance", desk, null);
        assertThat(done.get("status").asText()).isEqualTo("DELIVERED");

        JsonNode board = get("/api/valet/board", desk);
        assertThat(board.get("avgRetrievalMinutes").asDouble()).isEqualTo(6.0);
        assertThat(board.get("queue")).isEmpty();
        assertThat(created("/api/valet/tickets", desk, Map.of("car", "Creta", "plate", "AP28CD9012")).get("token").asText()).endsWith("-2");
    }
}
