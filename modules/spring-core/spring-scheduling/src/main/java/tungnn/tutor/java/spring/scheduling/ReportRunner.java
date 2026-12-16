package tungnn.tutor.java.spring.scheduling;

import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class ReportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ReportRunner.class);

    private final ReportService reports;

    public ReportRunner(ReportService reports) {
        this.reports = reports;
    }

    @Override
    public void run(ApplicationArguments args) {
        CompletableFuture<String> sales = reports.generate("sales");
        CompletableFuture<String> stock = reports.generate("stock");
        sales.thenCombine(stock, (first, second) -> first + "; " + second)
                .thenAccept(summary -> log.info("Reports ready: {}", summary))
                .join();
    }
}
