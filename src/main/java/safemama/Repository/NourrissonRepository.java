package safemama.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.Entity.Nourrisson;

public interface NourrissonRepository extends JpaRepository<Nourrisson, Long> {

    List<Nourrisson> findByMereId(Long mereId);
}