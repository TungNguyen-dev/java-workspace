package tungnn.tutor.java.spring.aop;

import org.springframework.stereotype.Service;

@Service
public class CalculatorService {

    @Measured
    public int add(int first, int second) {
        return first + second;
    }

    public int divide(int first, int second) {
        return first / second;
    }
}
