package tungnn.tutor.java.spring.agent;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class DogSearchTools {

    private final DogRepository dogs;

    public DogSearchTools(DogRepository dogs) {
        this.dogs = dogs;
    }

    @Tool(description = "Search the dogs that can still be adopted")
    public List<Dog> searchDogs(
            @ToolParam(description = "Words to look for, empty to list every dog", required = false) String keyword) {
        var available = dogs.findAvailable();
        if (keyword == null || keyword.isBlank()) {
            return available;
        }
        var words = Arrays.stream(keyword.toLowerCase(Locale.ROOT).split("[\\s,]+"))
                .filter(word -> !word.isEmpty())
                .toList();
        var matches = available.stream()
                .filter(dog -> {
                    var text = "%s %s %s %s"
                            .formatted(dog.name(), dog.breed(), dog.shelter(), dog.description())
                            .toLowerCase(Locale.ROOT);
                    return words.stream().anyMatch(text::contains);
                })
                .toList();
        // small models often search with words no description contains; an empty answer makes them invent an id
        return matches.isEmpty() ? available : matches;
    }
}
