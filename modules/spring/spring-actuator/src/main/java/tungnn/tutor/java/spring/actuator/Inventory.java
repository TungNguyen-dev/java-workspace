package tungnn.tutor.java.spring.actuator;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

@Component
public class Inventory {

    private final AtomicInteger stock = new AtomicInteger(10);
    private final Counter sales;
    private final Timer saleTimer;

    public Inventory(MeterRegistry registry) {
        this.sales = registry.counter("demo.sales");
        this.saleTimer = registry.timer("demo.sale.duration");
        registry.gauge("demo.stock", stock);
    }

    public int sell() {
        return saleTimer.record(() -> {
            sales.increment();
            return stock.updateAndGet(value -> Math.max(0, value - 1));
        });
    }

    public int stock() {
        return stock.get();
    }
}
