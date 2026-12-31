package tungnn.tutor.java.spring.datajpa.domain;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BookRepository extends JpaRepository<Book, Long> {

    List<Book> findByPublishedYearGreaterThanOrderByTitle(int year);

    @Query("""
        select new tungnn.tutor.java.spring.datajpa.domain.BookView(b.title, b.author.name)
        from Book b
        where b.author.name = :authorName
        order by b.title
        """)
    List<BookView> findViewsByAuthor(String authorName);

    @Query(
            value = "select new tungnn.tutor.java.spring.datajpa.domain.BookView(b.title, b.author.name) from Book b",
            countQuery = "select count(b) from Book b")
    Page<BookView> findViews(Pageable pageable);
}
