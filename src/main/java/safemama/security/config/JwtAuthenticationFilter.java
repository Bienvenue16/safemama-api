package safemama.security.config;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.service.JwtService;

/**
 * Filtre exécuté une seule fois par requête HTTP pour authentifier les appels portant un JWT Bearer.
 * Vérifie côté serveur la signature, l'expiration, l'état actif du compte et la version du token
 * afin de garantir une révocation immédiate des sessions (ENF-12 / ADM-02).
 */
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        // Pas de header Bearer → on laisse la chaîne continuer (les routes protégées renverront 401)
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();

        try {
            Jwt jwt = jwtService.decodeAndValidate(token);
            String subject = jwt.getSubject();
            if (subject == null) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }
            Long userId = Long.parseLong(subject);
            Number tokenVersionClaim = jwt.getClaim("tv");
            long tokenVersion = tokenVersionClaim != null ? tokenVersionClaim.longValue() : -1L;

            Utilisateur utilisateur = utilisateurRepository.findWithCspsById(userId).orElse(null);

            // Vérification serveur : compte existant, actif et session non révoquée
            if (utilisateur != null
                    && utilisateur.isActif()
                    && utilisateur.getTokenVersion() == tokenVersion) {

                Long cspsId = utilisateur.getCsps() != null ? utilisateur.getCsps().getId() : null;
                AuthenticatedUser principal = new AuthenticatedUser(
                        utilisateur.getId(),
                        utilisateur.getNumeroTelephone(),
                        utilisateur.getRole(),
                        cspsId,
                        utilisateur.getVillage(),
                        utilisateur.getFonction()
                );

                var authorities = List.of(new SimpleGrantedAuthority(utilisateur.getRole().asAuthority()));
                var authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                SecurityContextHolder.clearContext();
            }
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Token JWT rejeté sur {} : {}", request.getRequestURI(), ex.getMessage());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}