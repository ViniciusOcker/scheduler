package io.github.viniciusocker.scheduler.organizacao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembroOrganizacaoRepository extends JpaRepository<MembroOrganizacao, UUID> {

    Optional<MembroOrganizacao> findByOrganizacaoIdAndUsuarioId(UUID organizacaoId, UUID usuarioId);

    boolean existsByOrganizacaoIdAndUsuarioId(UUID organizacaoId, UUID usuarioId);

    List<MembroOrganizacao> findByUsuarioIdAndOrganizacaoStatus(UUID usuarioId, StatusOrganizacao status);

    List<MembroOrganizacao> findByOrganizacaoId(UUID organizacaoId);

    void deleteByOrganizacaoId(UUID organizacaoId);

    @Query(
            value = """
                    SELECT m FROM MembroOrganizacao m
                    JOIN FETCH m.organizacao o
                    JOIN FETCH o.dono
                    WHERE m.usuario.id = :usuarioId
                      AND o.status = :statusOrg
                      AND (:papel IS NULL OR m.papel = :papel)
                      AND (CAST(:nome AS string) IS NULL OR LOWER(o.nome) LIKE LOWER(CONCAT('%', CAST(:nome AS string), '%')))
                    """,
            countQuery = """
                    SELECT COUNT(m) FROM MembroOrganizacao m
                    JOIN m.organizacao o
                    WHERE m.usuario.id = :usuarioId
                      AND o.status = :statusOrg
                      AND (:papel IS NULL OR m.papel = :papel)
                      AND (CAST(:nome AS string) IS NULL OR LOWER(o.nome) LIKE LOWER(CONCAT('%', CAST(:nome AS string), '%')))
                    """
    )
    Page<MembroOrganizacao> buscarMinhasOrganizacoes(
            @Param("usuarioId") UUID usuarioId,
            @Param("statusOrg") StatusOrganizacao statusOrg,
            @Param("nome") String nome,
            @Param("papel") PapelOrganizacao papel,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT m FROM MembroOrganizacao m
                    JOIN FETCH m.usuario u
                    JOIN FETCH m.organizacao o
                    WHERE o.id = :organizacaoId
                      AND (:papel IS NULL OR m.papel = :papel)
                      AND (
                        CAST(:termo AS string) IS NULL
                        OR LOWER(u.nome) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                        OR LOWER(u.sobrenome) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                        OR LOWER(u.email) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                      )
                    """,
            countQuery = """
                    SELECT COUNT(m) FROM MembroOrganizacao m
                    JOIN m.usuario u
                    WHERE m.organizacao.id = :organizacaoId
                      AND (:papel IS NULL OR m.papel = :papel)
                      AND (
                        CAST(:termo AS string) IS NULL
                        OR LOWER(u.nome) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                        OR LOWER(u.sobrenome) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                        OR LOWER(u.email) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                      )
                    """
    )
    Page<MembroOrganizacao> buscarMembrosDaOrganizacao(
            @Param("organizacaoId") UUID organizacaoId,
            @Param("termo") String termo,
            @Param("papel") PapelOrganizacao papel,
            Pageable pageable
    );
}