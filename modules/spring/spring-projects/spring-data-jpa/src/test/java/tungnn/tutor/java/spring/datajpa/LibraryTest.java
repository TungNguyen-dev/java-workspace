package tungnn.tutor.java.spring.datajpa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tungnn.tutor.java.spring.datajpa.application.LibraryService;
import tungnn.tutor.java.spring.datajpa.domain.AuthorRepository;
import tungnn.tutor.java.spring.datajpa.domain.BookRepository;
import tungnn.tutor.java.spring.datajpa.domain.BookView;

@SpringBootTest
@Testcontainers
class LibraryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    LibraryService library;

    @Autowired
    BookRepository books;

    @Autowired
    AuthorRepository authors;

    @Test
    void publishesQueriesAndRollsBack() {
        library.publish("Le Guin", List.of("Earthsea", "The Dispossessed"), 1974);

        assertThat(books.findViewsByAuthor("Le Guin"))
                .extracting(BookView::title)
                .containsExactly("Earthsea", "The Dispossessed");
        assertThat(books.findByPublishedYearGreaterThanOrderByTitle(1970)).hasSize(2);

        assertThatThrownBy(() -> library.publish("Nobody", List.of("A", " "), 2000))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(authors.count()).isEqualTo(1);
    }
}
