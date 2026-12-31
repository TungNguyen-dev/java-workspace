package tungnn.tutor.java.spring.fileimport;

import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductApiController {

    private final ProductRepository products;

    public ProductApiController(ProductRepository products) {
        this.products = products;
    }

    @GetMapping
    public PagedModel<Product> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = PageUtils.DEFAULT_SIZE) int size) {
        return new PagedModel<>(products.findAll(PageUtils.of(page, size, Sort.by("sku"))));
    }
}
