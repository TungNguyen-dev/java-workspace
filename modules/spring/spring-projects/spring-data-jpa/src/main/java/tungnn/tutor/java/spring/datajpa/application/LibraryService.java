package tungnn.tutor.java.spring.datajpa.application;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tungnn.tutor.java.spring.datajpa.domain.Author;
import tungnn.tutor.java.spring.datajpa.domain.AuthorRepository;
import tungnn.tutor.java.spring.datajpa.domain.Book;
import tungnn.tutor.java.spring.datajpa.domain.BookRepository;
import tungnn.tutor.java.spring.datajpa.domain.BookView;

@Service
public class LibraryService {

    private final AuthorRepository authors;
    private final BookRepository books;

    public LibraryService(AuthorRepository authors, BookRepository books) {
        this.authors = authors;
        this.books = books;
    }

    public Page<BookView> books(Pageable pageable) {
        return books.findViews(pageable);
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
