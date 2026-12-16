package tungnn.tutor.java.spring.validation;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class PriceService {

    public BigDecimal total(@Positive BigDecimal unitPrice, @Min(1) int quantity) {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
