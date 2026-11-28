package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Vendors & tasks, maintenance, catering & kitchen sheet. */
class OperationsIT extends IntegrationTest {

    @Test
    void vendorTasksDriveReadiness() throws Exception {
        TestTenant t = newTenant("vend", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String coord = token(t, "COORDINATOR");
        JsonNode v = created("/api/vendors", owner, Map.of("category", "decor", "name", "Sri Lakshmi Decorators", "rating", 4.7, "inHouse", true));
        assertThat(v.get("category").asText()).isEqualTo("DECOR");
        call(HttpMethod.POST, "/api/vendors", coord, Map.of("category", "AV", "name", "X"), 403);

        String hallId = hall(owner, "Lawn", 2000, 250000, null);
        String b = book(owner, hallId, TODAY.plusDays(30), "FULL_DAY", 500, "IN_HOUSE").get("id").asText();
        JsonNode tasks = get("/api/vendors/tasks?bookingId=" + b, coord);
        assertThat(tasks).hasSize(4);
        boolean decorAssigned = false;
        for (JsonNode task : tasks) if (v.get("id").asText().equals(task.path("vendorId").asText())) decorAssigned = true;
        assertThat(decorAssigned).as("in-house decor vendor auto-assigned").isTrue();

        for (JsonNode task : tasks) {
            call(HttpMethod.PATCH, "/api/vendors/tasks/" + task.get("id").asText(), coord, Map.of("status", "DONE"), 200);
        }
        created("/api/vendors/tasks", coord, Map.of("bookingId", b, "task", "Fireworks permit", "dueDate", TODAY.plusDays(20).toString()));
        assertThat(get("/api/vendors/tasks?bookingId=" + b, coord)).hasSize(5);
    }

    @Test
    void maintenanceIssueLifecycleWithPhotoUpload() throws Exception {
        TestTenant t = newTenant("mnt", TenantPlan.PROFESSIONAL);
        String valet = token(t, "VALET");
        String tech = token(t, "MAINTENANCE");
        JsonNode r = created("/api/issues", valet, Map.of("area", "Electrical", "description", "Gate 2 light flickering",
                "priority", "HIGH", "withPhoto", true));
        String id = r.get("issue").get("id").asText();
        assertThat(r.get("photoUpload").get("url").asText()).contains(t.id().toString());

        call(HttpMethod.POST, "/api/issues/" + id + "/assign", valet, Map.of("assignee", "Suresh"), 403);
        call(HttpMethod.POST, "/api/issues/" + id + "/start", tech, null, 409);
        assertThat(post("/api/issues/" + id + "/assign", tech, Map.of("assignee", "Suresh")).get("status").asText()).isEqualTo("ASSIGNED");
        assertThat(post("/api/issues/" + id + "/start", tech, null).get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(post("/api/issues/" + id + "/resolve", tech, null).get("status").asText()).isEqualTo("RESOLVED");
        assertThat(get("/api/issues", tech)).isEmpty();
        assertThat(get("/api/issues?openOnly=false", tech)).hasSize(1);
        assertThat(get("/api/issues/" + id + "/photo", tech).get("url").asText()).isNotBlank();
    }

    @Test
    void menuToKitchenSheet() throws Exception {
        TestTenant t = newTenant("cater", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String kitchen = token(t, "KITCHEN");
        List<String> dishIds = new ArrayList<>();
        dishIds.add(created("/api/catering/dishes", kitchen, Map.of("course", "rice", "name", "Veg biryani", "veg", true, "portionGrams", 250)).get("id").asText());
        dishIds.add(created("/api/catering/dishes", kitchen, Map.of("course", "dessert", "name", "Double ka meetha", "veg", true,
                "portionGrams", 100, "extraPrice", 35)).get("id").asText());

        String hallId = hall(owner, "Lawn", 2000, 250000, null);
        String b = book(owner, hallId, TODAY.plusDays(20), "EVENING", 1000, "IN_HOUSE").get("id").asText();
        JsonNode menu = post("/api/catering/menus", kitchen, Map.of("bookingId", b));
        String menuId = menu.get("id").asText();

        call(HttpMethod.POST, "/api/catering/menus/" + menuId + "/advance", kitchen, null, 200); // TASTING
        call(HttpMethod.POST, "/api/catering/menus/" + menuId + "/advance", kitchen, null, 200); // APPROVED
        assertThat(call(HttpMethod.POST, "/api/catering/menus/" + menuId + "/advance", kitchen, null, 409).get("code").asText())
                .isEqualTo("MENU_EMPTY");

        call(HttpMethod.PUT, "/api/catering/menus/" + menuId + "/dishes", kitchen, Map.of("dishIds", dishIds), 200);
        call(HttpMethod.PUT, "/api/catering/menus/" + menuId + "/counts", kitchen,
                Map.of("headcount", 800, "jain", 40, "noOnionGarlic", 20, "diabetic", 10), 200);
        call(HttpMethod.PUT, "/api/catering/menus/" + menuId + "/counts", kitchen,
                Map.of("headcount", 50, "jain", 40, "noOnionGarlic", 20, "diabetic", 10), 400);

        JsonNode sheet = get("/api/catering/menus/" + menuId + "/kitchen-sheet", kitchen);
        assertThat(sheet.get("billedPlates").asInt()).isEqualTo(900); // min 90% of 1000 booked
        assertThat(sheet.get("lines")).hasSize(2);
        // 900 plates × 1.05 buffer × 250 g = 236.25 kg → rounded up to 236.3
        JsonNode biryani = sheet.get("lines").get(0).get("dish").asText().contains("biryani") ? sheet.get("lines").get(0) : sheet.get("lines").get(1);
        assertThat(new BigDecimal(biryani.get("quantityKg").asText())).isEqualByComparingTo("236.3");
        // (800 + 35) × 900
        assertThat(new BigDecimal(sheet.get("cateringValue").asText())).isEqualByComparingTo("751500.00");

        assertThat(post("/api/catering/menus/" + menuId + "/advance", kitchen, null).get("status").asText()).isEqualTo("SENT_TO_KITCHEN");
        call(HttpMethod.PUT, "/api/catering/menus/" + menuId + "/dishes", kitchen, Map.of("dishIds", dishIds), 409);
    }
}
