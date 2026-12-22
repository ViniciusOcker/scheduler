package io.github.viniciusocker.scheduler.usuario;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByEmailAndStatusNot(String email, StatusUsuario statusExcluido);

    boolean existsByEmailAndStatusNot(String email, StatusUsuario statusExcluido);

    List<Usuario> findByStatusAndUltimaAtividadeEmBefore(StatusUsuario status, Instant limiteInatividade);

    List<Usuario> findByStatusAndExclusaoFisicaPrevistaParaBefore(StatusUsuario status, Instant referencia);

    long countByStatus(StatusUsuario status);
}