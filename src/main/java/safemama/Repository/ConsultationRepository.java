package safemama.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.Entity.Consultation;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {

    List<Consultation> findByDossierIdOrderByDateConsultationDesc(Long dossierId);
}