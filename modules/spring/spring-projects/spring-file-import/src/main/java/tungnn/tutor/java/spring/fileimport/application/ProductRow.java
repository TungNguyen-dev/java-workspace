package tungnn.tutor.java.spring.fileimport.application;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ProductRow(
        @NotBlank(message = "must not be blank")
        @Pattern(regexp = "[A-Za-z0-9._-]{1,64}", message = "must be 1-64 letters, digits, '.', '_' or '-'")
        String sku,

        @NotBlank(message = "must not be blank") @Size(max = 200, message = "must be at most 200 characters")
        String name,

        @NotNull(message = "must not be blank")
        @Digits(integer = 10, fraction = 2, message = "must have at most 10 integer and 2 decimal digits")
        @PositiveOrZero(message = "must not be negative")
        BigDecimal price,

        @NotNull(message = "must not be blank") @PositiveOrZero(message = "must not be negative")
        Integer quantity) {}
