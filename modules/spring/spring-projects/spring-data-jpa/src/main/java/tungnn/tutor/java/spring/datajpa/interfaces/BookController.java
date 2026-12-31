package tungnn.tutor.java.spring.datajpa.interfaces;

import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.datajpa.application.LibraryService;
import tungnn.tutor.java.spring.datajpa.domain.BookView;

@RestController
@RequestMapping("/api/books")
public class BookController {

    public record PublishRequest(String author, List<String> titles, int year) {}

    private final LibraryService library;

    public BookController(LibraryService library) {
        this.library = library;
    }

    @GetMapping
    public PagedModel<BookView> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return new PagedModel<>(library.books(PageRequest.of(page, size, Sort.by("title"))));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void publish(@RequestBody PublishRequest request) {
        library.publish(request.author(), request.titles(), request.year());
    }
}
