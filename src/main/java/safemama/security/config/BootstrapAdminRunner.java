package safemama.security.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;
import safemama.common.util.PhoneNumberUtils;
import safemama.security.entity.Role;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;

/**
 * Crée automatiquement un compte administrateur initial au premier démarrage en profil "dev"
 * si aucun administrateur n'existe encore en base. Désactivé en "prod" et en "test".
 */
@Slf4j
@Component
@Profile("dev")
@ConditionalOnProperty(prefix = "safemama.admin.bootstrap", name = "enabled", havingValue = "true")
public class BootstrapAdminRunner implements ApplicationRunner {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminPhone;
    private final String adminPassword;

    public BootstrapAdminRunner(
            UtilisateurRepository utilisateurRepository,
            PasswordEncoder passwordEncoder,
            @Value("${safemama.admin.bootstrap.phone}") String adminPhone,
            @Value("${safemama.admin.bootstrap.password}") String adminPassword
    ) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminPhone = adminPhone;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (utilisateurRepository.existsByRole(Role.ADMIN)) {
            return;
        }

        String normalizedPhone = PhoneNumberUtils.normalize(adminPhone);
        Utilisateur admin = Utilisateur.builder()
                .nom("Admin")
                .prenom("SafeMama")
                .numeroTelephone(normalizedPhone)
                .email("admin@safemama.local")
                .motDePasseHash(passwordEncoder.encode(adminPassword))
                .role(Role.ADMIN)
                .fonction("Administrateur technique")
                .actif(true)
                .build();

        utilisateurRepository.save(admin);
        log.info("Compte administrateur initial créé (profil dev uniquement).");
    }
}