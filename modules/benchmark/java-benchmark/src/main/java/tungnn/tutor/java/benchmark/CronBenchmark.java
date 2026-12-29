package tungnn.tutor.java.benchmark;

import com.cronutils.model.time.ExecutionTime;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import tungnn.tutor.java.infra.cron.AwsCronUtils;
import tungnn.tutor.java.infra.cron.CronDialect;
import tungnn.tutor.java.infra.cron.CronUtils;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(2)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@State(Scope.Benchmark)
public class CronBenchmark {

    private String quartzExpression = "0 0/15 9-17 ? * MON-FRI";
    private String awsExpression = "0/15 9-17 ? * MON-FRI *";
    private ZonedDateTime referenceTime = ZonedDateTime.parse("2026-10-01T13:00:00Z");

    private ExecutionTime quartzExecutionTime;
    private ExecutionTime awsExecutionTime;

    @Setup
    public void createExecutionTimes() {
        quartzExecutionTime = CronUtils.executionTimeOf(quartzExpression, CronDialect.QUARTZ);
        awsExecutionTime = CronUtils.executionTimeOf(awsExpression, CronDialect.AWS);
    }

    @Benchmark
    public Optional<ZonedDateTime> quartzParseEveryCall() {
        return CronUtils.nextExecution(quartzExpression, CronDialect.QUARTZ, referenceTime);
    }

    @Benchmark
    public Optional<ZonedDateTime> quartzReusedExecutionTime() {
        return quartzExecutionTime.nextExecution(referenceTime);
    }

    @Benchmark
    public Optional<ZonedDateTime> awsParseEveryCall() {
        return AwsCronUtils.nextExecution(awsExpression, referenceTime);
    }

    @Benchmark
    public Optional<ZonedDateTime> awsReusedExecutionTime() {
        return awsExecutionTime.nextExecution(referenceTime);
    }
}
