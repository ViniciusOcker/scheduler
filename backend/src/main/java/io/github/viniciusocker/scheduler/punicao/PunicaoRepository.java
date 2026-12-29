package io.github.viniciusocker.scheduler.punicao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PunicaoRepository extends JpaRepository<Punicao, UUID> {

    List<Punicao> findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao tipoAlvo, UUID alvoId);

    List<Punicao> findByTipoAlvoAndAlvoIdOrderByCriadoEmDesc(TipoAlvoPunicao tipoAlvo, UUID alvoId);

    long countByTipoAlvoAndAlvoIdAndTipoIn(TipoAlvoPunicao tipoAlvo, UUID alvoId, List<TipoPunicao> tipos);

    /**
     * Contagem de strikes de um alvo: punicoes dos tipos informados que NAO foram
     * revogadas (perdoadas continuam contando). Ver {@link Punicao#contaComoStrike()}.
     */
    @Query("""
            SELECT COUNT(p) FROM Punicao p
            WHERE p.tipoAlvo = :tipoAlvo
              AND p.alvoId = :alvoId
              AND p.tipo IN :tipos
              AND p.revogadaEm IS NULL
            """)
    long countStrikes(
            @Param("tipoAlvo") TipoAlvoPunicao tipoAlvo,
            @Param("alvoId") UUID alvoId,
            @Param("tipos") List<TipoPunicao> tipos);
}