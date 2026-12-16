package tungnn.tutor.java.spring.httpclient;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/catalog")
public class CatalogController {

    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<Book> list() {
        return catalog.list();
    }

    @GetMapping("/{id}")
    public Book get(@PathVariable Long id) {
        return catalog.get(id);
    }
}
