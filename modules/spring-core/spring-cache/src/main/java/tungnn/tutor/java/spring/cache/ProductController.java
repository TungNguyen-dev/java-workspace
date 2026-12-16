package tungnn.tutor.java.spring.cache;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService products;

    public ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping("/{id}")
    public Product find(@PathVariable String id) {
        return products.find(id);
    }

    @PutMapping
    public Product save(@RequestBody Product product) {
        return products.save(product);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        products.delete(id);
    }
}
