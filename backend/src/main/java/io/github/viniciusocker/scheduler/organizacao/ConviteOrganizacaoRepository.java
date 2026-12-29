package io.github.viniciusocker.scheduler.organizacao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ConviteOrganizacaoRepository extends JpaRepository<ConviteOrganizacao, UUID> {

    boolean existsByOrganizacaoIdAndEmailConvidadoAndStatus(UUID organizacaoId, String emailConvidado, StatusConvite status);

    List<ConviteOrganizacao> findByEmailConvidadoAndStatusAndOrganizacaoStatus(
            String emailConvidado, StatusConvite statusConvite, StatusOrganizacao statusOrganizacao);

    List<ConviteOrganizacao> findByOrganizacaoIdOrderByCriadoEmDesc(UUID organizacaoId);

    void deleteByOrganizacaoId(UUID organizacaoId);

    @Query(
            value = """
                    SELECT c FROM ConviteOrganizacao c
                    JOIN FETCH c.organizacao o
                    WHERE o.id = :organizacaoId
                      AND (:status IS NULL OR c.status = :status)
                    """,
            countQuery = """
                    SELECT COUNT(c) FROM ConviteOrganizacao c
                    WHERE c.organizacao.id = :organizacaoId
                      AND (:status IS NULL OR c.status = :status)
                    """
    )
    Page<ConviteOrganizacao> buscarPorOrganizacaoEStatus(
            @Param("organizacaoId") UUID organizacaoId,
            @Param("status") StatusConvite status,
            Pageable pageable
    );
}