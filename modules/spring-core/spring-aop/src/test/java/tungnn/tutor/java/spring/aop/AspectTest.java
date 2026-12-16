package tungnn.tutor.java.spring.aop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AspectTest {

    @Autowired
    CalculatorService calculator;

    @Autowired
    MonitoringAspect aspect;

    @Test
    void interceptsCallsAndFailures() {
        assertThat(calculator.add(2, 3)).isEqualTo(5);
        assertThatThrownBy(() -> calculator.divide(1, 0)).isInstanceOf(ArithmeticException.class);

        assertThat(aspect.events())
                .containsExactlyInAnyOrder("before:add", "measured:add", "before:divide", "failed:divide");
    }
}
