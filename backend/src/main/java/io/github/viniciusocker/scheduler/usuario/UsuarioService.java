package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.LoginRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.RegistrarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.TokenResponse;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public PerfilUsuarioResponse registrar(RegistrarUsuarioRequest request) {
        String emailNormalizado = normalizarEmail(request.email());

        if (usuarioRepository.existsByEmailAndStatusNot(emailNormalizado, StatusUsuario.EXCLUIDO)) {
            throw new EmailJaCadastradoException(emailNormalizado);
        }

        Usuario usuario = Usuario.builder()
                .nome(request.nome().trim())
                .sobrenome(request.sobrenome().trim())
                .email(emailNormalizado)
                .senhaHash(passwordEncoder.encode(request.senha()))
                .build();

        Usuario salvo = usuarioRepository.save(usuario);
        return PerfilUsuarioResponse.de(salvo);
    }

    @Transactional
    public TokenResponse autenticar(LoginRequest request) {
        String emailNormalizado = normalizarEmail(request.email());

        Usuario usuario = usuarioRepository.findByEmailAndStatusNot(emailNormalizado, StatusUsuario.EXCLUIDO)
                .orElseThrow(CredenciaisInvalidasException::new);

        if (!passwordEncoder.matches(request.senha(), usuario.getSenhaHash())) {
            throw new CredenciaisInvalidasException();
        }

        usuario.registrarLogin();
        usuarioRepository.save(usuario);

        String token = jwtService.gerarToken(usuario.getId(), usuario.getPapeisGlobais());
        return new TokenResponse(token, jwtService.getExpiracaoSegundos());
    }

    @Transactional(readOnly = true)
    public PerfilUsuarioResponse buscarPerfil(Usuario usuarioAutenticado) {
        return PerfilUsuarioResponse.de(usuarioAutenticado);
    }

    @Transactional(readOnly = true)
    public Page<AuthDtos.UsuarioResumoResponse> buscarAtivosPorTermo(String termo, Pageable pageable) {
        String termoLimpo = normalizarTermoBusca(termo);
        if (termoLimpo == null || termoLimpo.length() < 3) {
            return Page.empty(pageable);
        }
        return usuarioRepository.buscarPorTermoEStatus(termoLimpo, StatusUsuario.ATIVO, pageable)
                .map(AuthDtos.UsuarioResumoResponse::de);
    }

    /**
     * O acesso a esta listagem (SYSADMIN, OPERADOR ou AUDITOR) e garantido pelo
     * {@code SecurityConfig} em {@code GET /admin/usuarios}.
     */
    @Transactional(readOnly = true)
    public Page<PerfilUsuarioResponse> listarComoAdmin(
            String termo,
            StatusUsuario status,
            PapelGlobal papel,
            Pageable pageable) {
        return usuarioRepository.buscarComoAdmin(normalizarTermoBusca(termo), status, papel, pageable)
                .map(PerfilUsuarioResponse::de);
    }

    private String normalizarTermoBusca(String termo) {
        if (termo == null || termo.isBlank()) {
            return null;
        }
        return termo.trim();
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}