package tungnn.tutor.java.core.sample.stream;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class StreamSample {

    static void main() {
        iterate();
        predicateNot();
    }

    private static void iterate() {
        Stream.iterate(0, n -> n <= 10, n -> n + 1).forEach(System.out::println);
    }

    private static void predicateNot() {
        List<String> names = List.of("Alice", "Bob", "Carol", "", "John");

        // No empty
        names.stream().filter(Predicate.not(String::isEmpty)).forEach(System.out::println);

        // Chainable
        names.stream()
                .filter(Predicate.not(String::isEmpty).and(s -> s.length() > 3))
                .forEach(System.out::println);
    }
}
