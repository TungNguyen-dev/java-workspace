package tungnn.tutor.java.spring.fileimport.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, String> {

    List<Product> findAllBySkuIn(Collection<String> skus);
}
