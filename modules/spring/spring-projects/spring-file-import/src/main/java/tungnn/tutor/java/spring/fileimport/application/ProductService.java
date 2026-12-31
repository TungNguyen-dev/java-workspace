package tungnn.tutor.java.spring.fileimport.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import tungnn.tutor.java.spring.fileimport.domain.Product;
import tungnn.tutor.java.spring.fileimport.domain.ProductRepository;

@Service
public class ProductService {

    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    public Page<Product> products(int page, int size) {
        return products.findAll(PageUtils.of(page, size, Sort.by("sku")));
    }
}
