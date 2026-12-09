package tungnn.tutor.java.spring.web;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/books")
public class BookController {

    private final Map<Long, Book> books = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @GetMapping
    public List<Book> list() {
        return List.copyOf(books.values());
    }

    @GetMapping(path = "/{id}", version = "1")
    public Book get(@PathVariable Long id) {
        return find(id);
    }

    @GetMapping(path = "/{id}", version = "2")
    public Map<String, Object> getV2(@PathVariable Long id) {
        Book book = find(id);
        return Map.of("id", book.id(), "label", book.title() + " by " + book.author());
    }

    @PostMapping
    public ResponseEntity<Book> create(@RequestBody Book request) {
        long id = sequence.incrementAndGet();
        Book book = new Book(id, request.title(), request.author());
        books.put(id, book);
        return ResponseEntity.created(URI.create("/api/books/" + id)).body(book);
    }

    @PutMapping("/{id}")
    public Book update(@PathVariable Long id, @RequestBody Book request) {
        find(id);
        Book book = new Book(id, request.title(), request.author());
        books.put(id, book);
        return book;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        find(id);
        books.remove(id);
        return ResponseEntity.noContent().build();
    }

    private Book find(Long id) {
        Book book = books.get(id);
        if (book == null) {
            throw new BookNotFoundException(id);
        }
        return book;
    }
}
