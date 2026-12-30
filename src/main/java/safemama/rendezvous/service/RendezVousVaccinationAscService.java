package safemama.rendezvous.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.admin.dto.RegleCalendrierResponse;
import safemama.admin.service.RegleCalendrierService;
import safemama.common.exception.ResourceNotFoundException;
import safemama.rendezvous.dto.BilanAscRequest;
import safemama.rendezvous.dto.GroupeVaccinalResume;
import safemama.rendezvous.entity.BilanVisiteAsc;
import safemama.rendezvous.entity.RendezVous;
import safemama.rendezvous.entity.StatutConfirmation;
import safemama.rendezvous.entity.StatutContact;
import safemama.rendezvous.entity.StatutVisiteAsc;
import safemama.rendezvous.entity.TypeRendezVous;
import safemama.rendezvous.entity.TypeVaccinPev;
import safemama.rendezvous.repository.BilanVisiteAscRepository;
import safemama.rendezvous.repository.RendezVousRepository;
import safemama.Repository.PatienteRepository;

@Service
@Transactional
public class RendezVousVaccinationAscService {

    private static final int TAILLE_MIN_GROUPE = 8;
    private static final int CAPACITE_FLACON = 10;

    private final RendezVousRepository rendezVousRepository;
    private final BilanVisiteAscRepository bilanVisiteAscRepository;
    private final ObjectProvider<RegleCalendrierService> regleCalendrierServiceProvider;
    private final PatienteRepository patienteRepository;

    public RendezVousVaccinationAscService(
            RendezVousRepository rendezVousRepository,
            BilanVisiteAscRepository bilanVisiteAscRepository,
            ObjectProvider<RegleCalendrierService> regleCalendrierServiceProvider,
            PatienteRepository patienteRepository) {
        this.rendezVousRepository = rendezVousRepository;
        this.bilanVisiteAscRepository = bilanVisiteAscRepository;
        this.regleCalendrierServiceProvider = regleCalendrierServiceProvider;
        this.patienteRepository = patienteRepository;
    }

    public RendezVous confirmerPresence(Long rdvId, boolean jointe) {
        RendezVous rdv = getOrThrow(rdvId);
        rdv.setStatutContact(jointe ? StatutContact.JOINTE : StatutContact.NON_JOINTE);
        rdv.setStatutConfirmation(jointe ? StatutConfirmation.CONFIRMEE : StatutConfirmation.NON_CONFIRMEE);
        if (jointe) {
            rdv.setDateConfirmation(LocalDateTime.now());
        }
        return rendezVousRepository.save(rdv);
    }

    /**
     * Patiente contactée au téléphone mais qui refuse de venir (touche DTMF 2).
     * Elle a été joignable (JOINTE) — seul l'engagement de venir est rompu.
     */
    public RendezVous refuserPresence(Long rdvId) {
        RendezVous rdv = getOrThrow(rdvId);
        rdv.setStatutContact(StatutContact.JOINTE);
        rdv.setStatutConfirmation(StatutConfirmation.NON_CONFIRMEE);
        rdv.setDateConfirmation(null);
        return rendezVousRepository.save(rdv);
    }

    public GroupeVaccinalResume filtrerGroupeVaccinal(
            Long cspsId, String typeVaccin, LocalDate dateDebut, LocalDate dateFin) {
        List<RendezVous> eligibles = rendezVousRepository
                .findByCspsIdAndTypeRendezVousAndDateHeurePrevueBetween(
                        cspsId,
                        TypeRendezVous.VACCINATION,
                        dateDebut.atStartOfDay(),
                        dateFin.atTime(23, 59, 59))
                .stream()
                .filter(r -> typeVaccin == null || typeVaccin.equalsIgnoreCase(r.getTypeVaccin()))
                .toList();

        long confirmes = eligibles.stream()
                .filter(r -> r.getStatutConfirmation() == StatutConfirmation.CONFIRMEE)
                .count();

        boolean optimise = confirmes >= TAILLE_MIN_GROUPE;
        String baseMessage = optimise
                ? "Seuil atteint (" + confirmes + "/" + CAPACITE_FLACON + " doses) : ouverture de flacon optimisée."
                : "En attente : " + confirmes + " confirmée(s), minimum " + TAILLE_MIN_GROUPE + " recommandé.";
        String message = TypeVaccinPev.estFlaconMultiDose(typeVaccin)
                ? baseMessage + " (Référentiel PEV : vaccin multi-dose, regrouper si possible)."
                : baseMessage;

        return new GroupeVaccinalResume(
                typeVaccin, eligibles.size(), (int) confirmes, TAILLE_MIN_GROUPE, optimise, message);
    }

    public RendezVous planifierRattrapage(Long rdvId, LocalDate dateObservation) {
        RendezVous rdv = getOrThrow(rdvId);
        LocalDate datePrevue = rdv.getDateHeurePrevue().toLocalDate();
        long joursRetard = Math.max(0, ChronoUnit.DAYS.between(datePrevue, dateObservation));

        RegleCalendrierResponse regle = regleActiveOuDefaut();
        int delaiMemeMois = regle != null ? regle.delaiRattrapageMemeMoisJours() : 7;
        int delaiHorsMois = regle != null ? regle.delaiRattrapageHorsMoisJours() : 14;
        int seuilAlerte = regle != null ? regle.seuilAlerteRetardJours() : 21;

        rdv.setStatutConfirmation(StatutConfirmation.MANQUE);
        rdv.setTypeRendezVous(TypeRendezVous.RATTRAPAGE);

        if (joursRetard >= seuilAlerte) {
            rdv.setAlerteImmunite(true);
            rdv.setDateRattrapageProposee(dateObservation.plusDays(delaiMemeMois).atTime(9, 0));
        } else if (dateObservation.getMonth() == datePrevue.getMonth()
                && dateObservation.getYear() == datePrevue.getYear()) {
            rdv.setAlerteImmunite(false);
            rdv.setDateRattrapageProposee(dateObservation.plusDays(delaiMemeMois).atTime(9, 0));
        } else {
            rdv.setAlerteImmunite(false);
            rdv.setDateRattrapageProposee(dateObservation.plusDays(delaiHorsMois).atTime(9, 0));
        }
        return rendezVousRepository.save(rdv);
    }

    public List<RendezVous> listerNonJointes(Long cspsId) {
        return rendezVousRepository.findByCspsIdAndStatutContact(cspsId, StatutContact.NON_JOINTE);
    }

    public int transmettreNonJointesAsc(Long cspsId) {
        List<RendezVous> nonJointes = listerNonJointes(cspsId);
        LocalDateTime now = LocalDateTime.now();
        for (RendezVous rdv : nonJointes) {
            rdv.setTransmisAsc(true);
            rdv.setDateTransmissionAsc(now);
        }
        rendezVousRepository.saveAll(nonJointes);
        return nonJointes.size();
    }

    public BilanVisiteAsc enregistrerBilanAsc(Long rdvId, BilanAscRequest req) {
        RendezVous rdv = getOrThrow(rdvId);

        BilanVisiteAsc bilan = new BilanVisiteAsc();
        bilan.setRendezVousId(rdvId);
        bilan.setAscId(req.ascId());
        bilan.setStatutVisite(req.statutVisite());
        bilan.setObservations(req.observations());
        BilanVisiteAsc saved = bilanVisiteAscRepository.save(bilan);

        if (req.statutVisite() == StatutVisiteAsc.INFORMEE_DOMICILE) {
            rdv.setStatutContact(StatutContact.JOINTE);
            rendezVousRepository.save(rdv);
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public long compterRendezVous(Long cspsId, Instant debut, Instant fin) {
        return recupererPeriode(cspsId, debut, fin).size();
    }

    @Transactional(readOnly = true)
    public double calculerTauxPresencePourcent(Long cspsId, Instant debut, Instant fin) {
        List<RendezVous> liste = recupererPeriode(cspsId, debut, fin);
        if (liste.isEmpty()) {
            return 0.0;
        }
        long confirmes = liste.stream()
                .filter(r -> r.getStatutConfirmation() == StatutConfirmation.CONFIRMEE)
                .count();
        return (confirmes * 100.0) / liste.size();
    }

    private List<RendezVous> recupererPeriode(Long cspsId, Instant debut, Instant fin) {
        LocalDateTime borneDebut = debut != null
                ? LocalDateTime.ofInstant(debut, ZoneOffset.UTC)
                : LocalDateTime.of(1970, 1, 1, 0, 0);
        LocalDateTime borneFin = fin != null
                ? LocalDateTime.ofInstant(fin, ZoneOffset.UTC)
                : LocalDateTime.of(2999, 12, 31, 23, 59, 59);

        if (cspsId != null) {
            return rendezVousRepository.findByCspsIdAndDateHeurePrevueBetween(cspsId, borneDebut, borneFin);
        }
        return rendezVousRepository.findByDateHeurePrevueBetween(borneDebut, borneFin);
    }

    private RegleCalendrierResponse regleActiveOuDefaut() {
        RegleCalendrierService regleService = regleCalendrierServiceProvider.getIfAvailable();
        if (regleService == null) {
            return null;
        }
        try {
            return regleService.consulterRegleActive();
        } catch (ResourceNotFoundException ex) {
            return null;
        }
    }

    private RendezVous getOrThrow(Long id) {
        return rendezVousRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rendez-vous introuvable : " + id));
    }

    /**
     * Lister les rendez-vous d'un CSPS (avec info patiente, jamais inventée).
     * Si cspsId est null, retourne tous les rendez-vous (admin uniquement).
     */
    @Transactional(readOnly = true)
    public java.util.List<safemama.rendezvous.dto.RendezVousListItemDTO> listerRendezVous(
            Long cspsId, LocalDate dateDebut, LocalDate dateFin) {

        java.util.List<RendezVous> vus;
        if (dateDebut != null && dateFin != null) {
            if (cspsId != null) {
                vus = rendezVousRepository.findByCspsIdAndDateHeurePrevueBetween(
                        cspsId, dateDebut.atStartOfDay(), dateFin.atTime(23, 59, 59));
            } else {
                vus = rendezVousRepository.findByDateHeurePrevueBetween(
                        dateDebut.atStartOfDay(), dateFin.atTime(23, 59, 59));
            }
        } else if (cspsId != null) {
            vus = rendezVousRepository.findByCspsId(cspsId);
        } else {
            vus = rendezVousRepository.findAll();
        }

        return vus.stream()
                .sorted(java.util.Comparator.comparing(RendezVous::getDateHeurePrevue))
                .map(rdv -> toListItem(rdv))
                .toList();
    }

    private safemama.rendezvous.dto.RendezVousListItemDTO toListItem(RendezVous rdv) {
        String prenom = null;
        String nom = null;
        try {
            safemama.Entity.Patiente p = patienteRepository.findById(rdv.getPatienteId()).orElse(null);
            if (p != null) {
                prenom = p.getPrenom();
                nom = p.getNom();
            }
        } catch (Exception ignored) { /* ignorer — patiente absente de la BDD */ }
        return new safemama.rendezvous.dto.RendezVousListItemDTO(
                rdv.getId(),
                rdv.getPatienteId(),
                prenom,
                nom,
                rdv.getTypeRendezVous(),
                rdv.getTypeVaccin(),
                rdv.getDateHeurePrevue(),
                rdv.getStatutContact(),
                rdv.getStatutConfirmation(),
                rdv.getDateConfirmation(),
                rdv.getDateRattrapageProposee(),
                rdv.isAlerteImmunite(),
                rdv.isTransmisAsc(),
                rdv.getDateTransmissionAsc());
    }
}
