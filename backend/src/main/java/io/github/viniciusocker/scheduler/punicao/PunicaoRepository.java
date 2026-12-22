package io.github.viniciusocker.scheduler.punicao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PunicaoRepository extends JpaRepository<Punicao, UUID> {

    List<Punicao> findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao tipoAlvo, UUID alvoId);

    List<Punicao> findByTipoAlvoAndAlvoIdOrderByCriadoEmDesc(TipoAlvoPunicao tipoAlvo, UUID alvoId);

    long countByTipoAlvoAndAlvoIdAndTipoIn(TipoAlvoPunicao tipoAlvo, UUID alvoId, List<TipoPunicao> tipos);
}