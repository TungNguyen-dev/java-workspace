package tungnn.tutor.java.spring.fileimport.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportRowErrorRepository extends JpaRepository<ImportRowError, String> {

    Page<ImportRowError> findByJobId(String jobId, Pageable pageable);
}
