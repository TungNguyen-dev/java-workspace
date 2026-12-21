package tungnn.tutor.java.spring.actuator;

import java.util.Map;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.stereotype.Component;

@Component
@Endpoint(id = "inventory")
public class InventoryEndpoint {

    private final Inventory inventory;

    public InventoryEndpoint(Inventory inventory) {
        this.inventory = inventory;
    }

    @ReadOperation
    public Map<String, Integer> read() {
        return Map.of("stock", inventory.stock());
    }

    @WriteOperation
    public Map<String, Integer> sell() {
        return Map.of("stock", inventory.sell());
    }
}
