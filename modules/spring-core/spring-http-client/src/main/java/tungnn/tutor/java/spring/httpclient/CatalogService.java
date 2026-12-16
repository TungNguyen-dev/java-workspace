package tungnn.tutor.java.spring.httpclient;

import java.util.List;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpServerErrorException;

@Service
public class CatalogService {

    private final BookApi books;

    public CatalogService(BookApi books) {
        this.books = books;
    }

    @Retryable(includes = HttpServerErrorException.class, maxRetries = 2, delay = 200)
    @ConcurrencyLimit(5)
    public List<Book> list() {
        return books.list();
    }

    public Book get(Long id) {
        return books.get(id);
    }
}
