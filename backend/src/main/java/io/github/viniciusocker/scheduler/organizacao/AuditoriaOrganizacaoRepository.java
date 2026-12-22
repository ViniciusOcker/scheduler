package io.github.viniciusocker.scheduler.organizacao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditoriaOrganizacaoRepository extends JpaRepository<AuditoriaOrganizacao, UUID> {

    List<AuditoriaOrganizacao> findByOrganizacaoIdOrderByCriadoEmDesc(UUID organizacaoId);

    void deleteByOrganizacaoId(UUID organizacaoId);
}