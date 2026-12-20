package safemama.admin.mapper;

import org.springframework.stereotype.Component;

import safemama.admin.dto.CspsResponse;
import safemama.admin.entity.Csps;

/**
 * Convertit l'entité Csps en DTO de sortie.
 */
@Component
public class CspsMapper {

    public CspsResponse toResponse(Csps csps) {
        return new CspsResponse(
                csps.getId(),
                csps.getNom(),
                csps.getLocalite(),
                csps.isActif(),
                csps.getCreatedAt(),
                csps.getUpdatedAt()
        );
    }
}