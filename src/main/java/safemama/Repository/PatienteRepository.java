package safemama.Repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

import safemama.Entity.Patiente;

public interface PatienteRepository extends JpaRepository<Patiente, Long> {

    List<Patiente> findByCspsId(Long cspsId);

    List<Patiente> findByNumeroTelephone(String numeroTelephone);

    boolean existsByNumeroTelephone(String numeroTelephone);
}