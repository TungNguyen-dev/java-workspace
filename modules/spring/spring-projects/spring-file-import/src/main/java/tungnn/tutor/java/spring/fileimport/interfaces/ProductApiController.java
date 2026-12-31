package tungnn.tutor.java.spring.fileimport.interfaces;

import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.fileimport.application.PageUtils;
import tungnn.tutor.java.spring.fileimport.application.ProductService;
import tungnn.tutor.java.spring.fileimport.domain.Product;

@RestController
@RequestMapping("/api/products")
public class ProductApiController {

    private final ProductService products;

    public ProductApiController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    public PagedModel<Product> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = PageUtils.DEFAULT_SIZE) int size) {
        return new PagedModel<>(products.products(page, size));
    }
}
