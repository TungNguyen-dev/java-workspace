package tungnn.tutor.java.spring.fileimport.application;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Component;

@Component
public class RowValidator {

    private static final int MAX_VALUE_LENGTH = 100;
    private static final int MAX_NUMBER_LENGTH = 40;

    public record FieldError(String field, String message) {}

    public record Result(ProductRow product, List<FieldError> errors) {}

    private final Validator validator;

    public RowValidator(Validator validator) {
        this.validator = validator;
    }

    public Result validate(ImportRow row) {
        List<FieldError> errors = new ArrayList<>();
        BigDecimal price = number(row, "price", BigDecimal::new, "must be a number", errors);
        Integer quantity = number(row, "quantity", Integer::valueOf, "must be a whole number", errors);
        ProductRow product = new ProductRow(value(row, "sku"), value(row, "name"), price, quantity);

        List<String> unparsed = errors.stream().map(FieldError::field).toList();
        for (ConstraintViolation<ProductRow> violation : validator.validate(product)) {
            String field = violation.getPropertyPath().toString();
            if (!unparsed.contains(field)) {
                errors.add(error(field, violation.getMessage(), value(row, field)));
            }
        }
        return new Result(product, errors);
    }

    public static FieldError error(String field, String message, String value) {
        if (value == null) {
            return new FieldError(field, message);
        }
        String shown = value.length() > MAX_VALUE_LENGTH ? value.substring(0, MAX_VALUE_LENGTH) + "..." : value;
        return new FieldError(field, message + ": '" + shown + "'");
    }

    private static <T> T number(
            ImportRow row, String field, Function<String, T> parser, String message, List<FieldError> errors) {
        String value = value(row, field);
        if (value == null) {
            return null;
        }
        try {
            // Parsing an enormous digit string is quadratic, and no valid value is that long
            if (value.length() <= MAX_NUMBER_LENGTH) {
                return parser.apply(value);
            }
        } catch (NumberFormatException _) {
        }
        errors.add(error(field, message, value));
        return null;
    }

    private static String value(ImportRow row, String field) {
        String value = row.values().get(field);
        return value == null || value.isBlank() ? null : value.strip();
    }
}
