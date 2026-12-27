package safemama.Repository;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.Entity.Accompagnant;

public interface AccompagnantRepository extends JpaRepository<Accompagnant, Long> {
}