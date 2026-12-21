package tungnn.tutor.java.spring.validation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;

public record BookRequest(
        @Null(groups = OnCreate.class) @NotNull(groups = OnUpdate.class)
        Long id,

        @NotBlank(groups = {OnCreate.class, OnUpdate.class}) String title,
        @Isbn(groups = {OnCreate.class, OnUpdate.class}) String isbn) {

    public interface OnCreate {}

    public interface OnUpdate {}
}
