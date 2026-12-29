package io.github.viniciusocker.scheduler.organizacao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizacaoRepository extends JpaRepository<Organizacao, UUID> {

    Optional<Organizacao> findByIdAndStatusNot(UUID id, StatusOrganizacao status);

    /** Organizacoes nao excluidas cujo dono seja o usuario informado (cascata de bloqueio). */
    List<Organizacao> findByDonoIdAndStatusNot(UUID donoId, StatusOrganizacao status);

    List<Organizacao> findByStatusAndUltimaAtividadeEmBefore(StatusOrganizacao status, Instant limite);

    List<Organizacao> findByStatusAndExclusaoFisicaPrevistaParaBefore(StatusOrganizacao status, Instant referencia);

    long countByStatus(StatusOrganizacao status);

    @Query(value = """
            SELECT o FROM Organizacao o
            JOIN FETCH o.dono
            WHERE (CAST(:nome AS string) IS NULL OR LOWER(o.nome) LIKE LOWER(CONCAT('%', CAST(:nome AS string), '%')))
              AND (:status IS NULL OR o.status = :status)
            """,
            countQuery = """
                    SELECT COUNT(o) FROM Organizacao o
                    WHERE (CAST(:nome AS string) IS NULL OR LOWER(o.nome) LIKE LOWER(CONCAT('%', CAST(:nome AS string), '%')))
                      AND (:status IS NULL OR o.status = :status)
                    """)
    Page<Organizacao> buscarTodasComFiltros(
            @Param("nome") String nome,
            @Param("status") StatusOrganizacao status,
            Pageable pageable);
}