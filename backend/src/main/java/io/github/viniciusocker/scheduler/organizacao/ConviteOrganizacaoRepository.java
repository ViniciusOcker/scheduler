package io.github.viniciusocker.scheduler.organizacao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConviteOrganizacaoRepository extends JpaRepository<ConviteOrganizacao, UUID> {

    boolean existsByOrganizacaoIdAndEmailConvidadoAndStatus(UUID organizacaoId, String emailConvidado, StatusConvite status);

    List<ConviteOrganizacao> findByEmailConvidadoAndStatusAndOrganizacaoStatus(
            String emailConvidado, StatusConvite statusConvite, StatusOrganizacao statusOrganizacao);

    List<ConviteOrganizacao> findByOrganizacaoIdOrderByCriadoEmDesc(UUID organizacaoId);

    void deleteByOrganizacaoId(UUID organizacaoId);
}