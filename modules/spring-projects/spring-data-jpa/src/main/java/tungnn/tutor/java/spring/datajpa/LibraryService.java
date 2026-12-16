package tungnn.tutor.java.spring.datajpa;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LibraryService {

    private final AuthorRepository authors;
    private final BookRepository books;

    public LibraryService(AuthorRepository authors, BookRepository books) {
        this.authors = authors;
        this.books = books;
    }

    @Transactional
    public void publish(String authorName, List<String> titles, int year) {
        Author author = authors.save(new Author(authorName));
        for (String title : titles) {
            if (title.isBlank()) {
                // Thrown after the author is saved to show that the whole transaction rolls back.
                throw new IllegalArgumentException("Title must not be blank");
            }
            books.save(new Book(title, year, author));
        }
    }
}
