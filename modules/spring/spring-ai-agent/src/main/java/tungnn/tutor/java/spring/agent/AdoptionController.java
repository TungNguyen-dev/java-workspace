package tungnn.tutor.java.spring.agent;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AdoptionController {

    record Answer(String answer) {}

    private final AdoptionService adoptions;
    private final DogRepository dogs;

    public AdoptionController(AdoptionService adoptions, DogRepository dogs) {
        this.adoptions = adoptions;
        this.dogs = dogs;
    }

    @PostMapping("/adoptions")
    AdoptionResponse start(@RequestBody AdoptionRequest request) {
        return adoptions.start(request.text());
    }

    @PostMapping("/adoptions/{runId}/answer")
    AdoptionResponse answer(@PathVariable String runId, @RequestBody Answer body) {
        return adoptions.answer(runId, body.answer());
    }

    @GetMapping("/dogs")
    List<Dog> dogs() {
        return dogs.findAll();
    }
}
