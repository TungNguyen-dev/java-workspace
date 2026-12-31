package tungnn.tutor.java.spring.fileimport.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.UuidGenerator;

@Entity
public class Product {

    // IDENTITY would disable JDBC insert batching
    @Id
    @UuidGenerator
    private String id;

    private String sku;
    private String name;

    @Column(name = "price_cents")
    @Convert(converter = PriceConverter.class)
    private BigDecimal price;

    private int quantity;

    @Convert(converter = InstantConverter.class)
    private Instant updatedAt;

    protected Product() {}

    public Product(String sku) {
        this.sku = sku;
    }

    public void update(String newName, BigDecimal newPrice, int newQuantity, Instant now) {
        this.name = newName;
        this.price = newPrice;
        this.quantity = newQuantity;
        this.updatedAt = now;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getQuantity() {
        return quantity;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
