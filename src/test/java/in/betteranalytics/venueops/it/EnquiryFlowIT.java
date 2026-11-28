package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.integration.HmacVerifier;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EnquiryFlowIT extends IntegrationTest {

    @Autowired TenantRepository tenants;

    @Test
    void pipelineFromNewToInterestedThenLost() throws Exception {
        TestTenant t = newTenant("enq", TenantPlan.PROFESSIONAL);
        String coord = token(t, "COORDINATOR");
        String id = created("/api/enquiries", coord, Map.of("customerName", "Kiran Kumar", "phone", "9876500002",
                "eventType", "Wedding", "eventDate", TODAY.plusDays(40).toString(), "guests", 800, "source", "WHATSAPP")).get("id").asText();

        JsonNode e = post("/api/enquiries/" + id + "/calls", coord, Map.of("note", "Spoke to father"));
        assertThat(e.get("stage").asText()).isEqualTo("CONTACTED");
        assertThat(e.get("followUpOn").asText()).isEqualTo(TODAY.plusDays(2).toString());

        assertThat(post("/api/enquiries/" + id + "/advance", coord, null).get("stage").asText()).isEqualTo("FOLLOW_UP");
        assertThat(post("/api/enquiries/" + id + "/advance", coord, null).get("stage").asText()).isEqualTo("INTERESTED");
        JsonNode err = call(HttpMethod.POST, "/api/enquiries/" + id + "/advance", coord, null, 409);
        assertThat(err.get("code").asText()).isEqualTo("CONFIRM_VIA_BOOKING");

        assertThat(get("/api/enquiries/" + id + "/history", coord)).hasSizeGreaterThanOrEqualTo(4);
        assertThat(get("/api/enquiries/pipeline", coord).get("INTERESTED").asInt()).isEqualTo(1);

        assertThat(post("/api/enquiries/" + id + "/lost", coord, Map.of("reason", "Budget")).get("stage").asText()).isEqualTo("LOST");
        call(HttpMethod.POST, "/api/enquiries/" + id + "/calls", coord, null, 409);
    }

    @Test
    void overdueFollowUpsAppearAfterTheDateSlips() throws Exception {
        TestTenant t = newTenant("fu", TenantPlan.PROFESSIONAL);
        String coord = token(t, "COORDINATOR");
        created("/api/enquiries", coord, Map.of("customerName", "Late Lead", "phone", "9876500003", "eventType", "Reception", "source", "PHONE"));
        assertThat(get("/api/enquiries/follow-ups", coord).get("today")).hasSize(1);
        clock.advance(Duration.ofDays(3));
        assertThat(get("/api/enquiries/follow-ups", coord).get("overdue")).hasSize(1);
    }

    @Test
    void validationRejectsBadPhone() throws Exception {
        TestTenant t = newTenant("val", TenantPlan.PROFESSIONAL);
        JsonNode err = call(HttpMethod.POST, "/api/enquiries", token(t, "OWNER"),
                Map.of("customerName", "X", "phone", "12", "eventType", "Wedding", "source", "PHONE"), 400);
        assertThat(err.get("code").asText()).isEqualTo("VALIDATION");
    }

    @Test
    void signedWebhookCreatesEnquiryAndUnsignedIsRejected() throws Exception {
        TestTenant t = newTenant("hook", TenantPlan.PROFESSIONAL);
        String secret = tenants.findById(t.id()).orElseThrow().getWebhookSecret();
        String body = "{\"name\":\"Voice Caller\",\"phone\":\"9876500009\",\"eventType\":\"Wedding\",\"guests\":500,\"source\":\"AI_VOICE\"}";

        call(HttpMethod.POST, "/api/webhooks/" + t.slug() + "/enquiries", null, body, 401, Map.of("X-Signature", "bad"));
        JsonNode ok = call(HttpMethod.POST, "/api/webhooks/" + t.slug() + "/enquiries", null, body, 201,
                Map.of("X-Signature", HmacVerifier.sign(secret, body)));
        assertThat(ok.get("enquiryId").asText()).isNotBlank();

        JsonNode list = get("/api/enquiries", token(t, "OWNER"));
        assertThat(list).hasSize(1);
        assertThat(list.get(0).get("source").asText()).isEqualTo("AI_VOICE");
    }
}
