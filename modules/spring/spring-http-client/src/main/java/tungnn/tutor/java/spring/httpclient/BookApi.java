package tungnn.tutor.java.spring.httpclient;

import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/api/books")
public interface BookApi {

    @GetExchange
    List<Book> list();

    @GetExchange("/{id}")
    Book get(@PathVariable Long id);
}
