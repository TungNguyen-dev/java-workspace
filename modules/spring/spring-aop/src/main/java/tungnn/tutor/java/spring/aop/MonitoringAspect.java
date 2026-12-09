package tungnn.tutor.java.spring.aop;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class MonitoringAspect {

    private static final Logger log = LoggerFactory.getLogger(MonitoringAspect.class);

    private final List<String> events = new CopyOnWriteArrayList<>();

    @Before("within(tungnn.tutor.java.spring.aop.CalculatorService)")
    public void logCall(JoinPoint joinPoint) {
        events.add("before:" + joinPoint.getSignature().getName());
    }

    @Around("@annotation(tungnn.tutor.java.spring.aop.Measured)")
    public Object measure(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            long micros = (System.nanoTime() - start) / 1_000;
            log.info("{} took {} us", joinPoint.getSignature().toShortString(), micros);
            events.add("measured:" + joinPoint.getSignature().getName());
        }
    }

    @AfterThrowing(pointcut = "within(tungnn.tutor.java.spring.aop.CalculatorService)", throwing = "failure")
    public void logFailure(JoinPoint joinPoint, Exception failure) {
        log.warn("{} failed: {}", joinPoint.getSignature().toShortString(), failure.getMessage());
        events.add("failed:" + joinPoint.getSignature().getName());
    }

    public List<String> events() {
        return events;
    }
}
