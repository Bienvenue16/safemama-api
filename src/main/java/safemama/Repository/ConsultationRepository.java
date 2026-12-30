package safemama.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import safemama.Entity.Consultation;
import safemama.Entity.TypeConsultation;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {

    List<Consultation> findByDossierIdOrderByDateConsultationDesc(Long dossierId);

    List<Consultation> findByDossierPatienteCspsIdAndDateConsultation(Long cspsId, java.time.LocalDate date);

    long countByDossierPatienteCspsIdAndDateConsultation(Long cspsId, java.time.LocalDate date);

    boolean existsByDossierIdAndTypeConsultation(
        Long dossierId,
        TypeConsultation typeConsultation
    );

    boolean existsByEcheanceId(Long echeanceId);
}