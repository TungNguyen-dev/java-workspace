package tungnn.tutor.java.spring.scheduling;

import java.util.concurrent.CompletableFuture;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    @Async("reportExecutor")
    public CompletableFuture<String> generate(String name) {
        Thread current = Thread.currentThread();
        return CompletableFuture.completedFuture(
                name + " built on " + current.getName() + " virtual=" + current.isVirtual());
    }
}
