package tungnn.tutor.java.spring.dataredis.domain;

import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface SessionRepository extends CrudRepository<Session, String> {

    List<Session> findByUser(String user);
}
