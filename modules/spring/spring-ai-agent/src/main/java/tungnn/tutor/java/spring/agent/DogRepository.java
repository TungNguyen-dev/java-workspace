package tungnn.tutor.java.spring.agent;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DogRepository {

    private static final String SELECT_DOG = "SELECT id, name, breed, age, shelter, description FROM dog";
    private static final String NOT_BOOKED = " NOT EXISTS (SELECT 1 FROM pickup p WHERE p.dog_id = dog.id)";

    private final JdbcClient jdbc;

    public DogRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Dog> findAll() {
        return jdbc.sql(SELECT_DOG + " ORDER BY id").query(Dog.class).list();
    }

    public List<Dog> findAvailable() {
        return jdbc.sql(SELECT_DOG + " WHERE" + NOT_BOOKED + " ORDER BY id")
                .query(Dog.class)
                .list();
    }

    public Optional<Dog> findAvailable(int id) {
        return jdbc.sql(SELECT_DOG + " WHERE id = ? AND" + NOT_BOOKED)
                .param(id)
                .query(Dog.class)
                .optional();
    }

    public Optional<PickupConfirmation> findPickup(int dogId, String runId) {
        return jdbc.sql("""
            SELECT p.id AS pickup_id, d.id AS dog_id, d.name AS dog_name, p.pickup_date, p.adopter_name
            FROM pickup p JOIN dog d ON d.id = p.dog_id
            WHERE p.dog_id = ? AND p.run_id = ?
            """)
                .param(dogId)
                .param(runId)
                .query(PickupConfirmation.class)
                .optional();
    }

    public void insertPickup(int dogId, LocalDate pickupDate, String adopterName, String runId) {
        jdbc.sql("INSERT INTO pickup (dog_id, pickup_date, adopter_name, run_id) VALUES (?, ?, ?, ?)")
                .param(dogId)
                .param(pickupDate)
                .param(adopterName)
                .param(runId)
                .update();
    }
}
