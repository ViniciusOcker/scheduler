package io.github.viniciusocker.scheduler.organizacao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizacaoRepository extends JpaRepository<Organizacao, UUID> {

    Optional<Organizacao> findByIdAndStatusNot(UUID id, StatusOrganizacao status);

    List<Organizacao> findByStatusAndUltimaAtividadeEmBefore(StatusOrganizacao status, Instant limite);

    List<Organizacao> findByStatusAndExclusaoFisicaPrevistaParaBefore(StatusOrganizacao status, Instant referencia);

    long countByStatus(StatusOrganizacao status);
}