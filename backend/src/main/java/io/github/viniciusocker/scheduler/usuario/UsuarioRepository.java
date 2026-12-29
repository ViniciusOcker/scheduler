package io.github.viniciusocker.scheduler.usuario;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByIdAndStatusNot(UUID id, StatusUsuario statusExcluido);

    Optional<Usuario> findByEmailAndStatusNot(String email, StatusUsuario statusExcluido);

    boolean existsByEmailAndStatusNot(String email, StatusUsuario statusExcluido);

    List<Usuario> findByStatusAndUltimaAtividadeEmBefore(StatusUsuario status, Instant limiteInatividade);

    List<Usuario> findByStatusAndExclusaoFisicaPrevistaParaBefore(StatusUsuario status, Instant referencia);

    long countByStatus(StatusUsuario status);

    @Query("""
            SELECT u FROM Usuario u
            WHERE u.status = :statusAtivo
              AND (
                LOWER(u.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
                OR LOWER(u.sobrenome) LIKE LOWER(CONCAT('%', :termo, '%'))
                OR LOWER(u.email) LIKE LOWER(CONCAT('%', :termo, '%'))
              )
            """)
    Page<Usuario> buscarPorTermoEStatus(
            @Param("termo") String termo,
            @Param("statusAtivo") StatusUsuario statusAtivo,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT u FROM Usuario u
            LEFT JOIN u.papeisGlobais p
            WHERE (:status IS NULL OR u.status = :status)
              AND (:papel IS NULL OR p = :papel)
              AND (
                CAST(:termo AS string) IS NULL
                OR LOWER(u.nome) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                OR LOWER(u.sobrenome) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
                OR LOWER(u.email) LIKE LOWER(CONCAT('%', CAST(:termo AS string), '%'))
              )
            """)
    Page<Usuario> buscarComoAdmin(
            @Param("termo") String termo,
            @Param("status") StatusUsuario status,
            @Param("papel") PapelGlobal papel,
            Pageable pageable
    );
}