package tungnn.tutor.java.spring.actuator;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class InventoryHealthIndicator implements HealthIndicator {

    private final Inventory inventory;

    public InventoryHealthIndicator(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Health health() {
        int stock = inventory.stock();
        Health.Builder builder = stock > 0 ? Health.up() : Health.outOfService();
        return builder.withDetail("stock", stock).build();
    }
}
