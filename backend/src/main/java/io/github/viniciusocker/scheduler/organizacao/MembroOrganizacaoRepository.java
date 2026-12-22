package io.github.viniciusocker.scheduler.organizacao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembroOrganizacaoRepository extends JpaRepository<MembroOrganizacao, UUID> {

    Optional<MembroOrganizacao> findByOrganizacaoIdAndUsuarioId(UUID organizacaoId, UUID usuarioId);

    boolean existsByOrganizacaoIdAndUsuarioId(UUID organizacaoId, UUID usuarioId);

    List<MembroOrganizacao> findByUsuarioIdAndOrganizacaoStatus(UUID usuarioId, StatusOrganizacao status);

    List<MembroOrganizacao> findByOrganizacaoId(UUID organizacaoId);

    void deleteByOrganizacaoId(UUID organizacaoId);
}