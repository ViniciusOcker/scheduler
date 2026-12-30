package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.LoginRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.RegistrarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.TokenResponse;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import io.github.viniciusocker.scheduler.usuario.excecao.UsuarioNaoEncontradaException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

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

    /**
     * Autoedicao do perfil pelo proprio usuario autenticado: apenas
     * nome/sobrenome (e-mail e identidade, senha tem fluxo proprio).
     * O escopo e sempre o principal da requisicao — nenhum usuario edita
     * o perfil de outro por esta rota. A entidade do principal e
     * desanexada (carregada pelo filtro JWT), portanto re-buscada aqui.
     */
    @Transactional
    public PerfilUsuarioResponse atualizarMeuPerfil(
            Usuario usuarioAutenticado,
            AuthDtos.AtualizarMeuPerfilRequest request) {
        Usuario usuario = buscarNaoExcluido(usuarioAutenticado.getId());
        usuario.atualizarDadosBasicos(request.nome().trim(), request.sobrenome().trim());
        return PerfilUsuarioResponse.de(usuarioRepository.save(usuario));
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

    // ---------------------------------------------------------------------
    // IAM administrativo embutido (temporario — ate a substituicao por um
    // servico de autenticacao dedicado). A autorizacao por papel global e
    // exclusivamente do SecurityConfig; aqui ficam apenas as regras de dominio.
    // Nao ha operacao de exclusao de usuarios por decisao de escopo (IAM
    // minimo). Nao ha schema novo: nenhuma alteracao de entidade/coluna.
    // ---------------------------------------------------------------------

    /**
     * Cria usuario pela administracao global, reutilizando a normalizacao de
     * e-mail, a validacao de duplicidade e a codificacao BCrypt do fluxo publico
     * de registro. Os papeis iniciais sao opcionais; o papel base {@code USUARIO}
     * e sempre incluido.
     */
    @Transactional
    public PerfilUsuarioResponse criarComoAdmin(AdminUsuarioDtos.CriarUsuarioRequest request) {
        String emailNormalizado = normalizarEmail(request.email());

        if (usuarioRepository.existsByEmailAndStatusNot(emailNormalizado, StatusUsuario.EXCLUIDO)) {
            throw new EmailJaCadastradoException(emailNormalizado);
        }

        Set<PapelGlobal> papeis = new HashSet<>();
        papeis.add(PapelGlobal.USUARIO);
        if (request.papeis() != null) {
            papeis.addAll(request.papeis());
        }

        Usuario usuario = Usuario.builder()
                .nome(request.nome().trim())
                .sobrenome(request.sobrenome().trim())
                .email(emailNormalizado)
                .senhaHash(passwordEncoder.encode(request.senha()))
                .papeisGlobais(papeis)
                .build();

        return PerfilUsuarioResponse.de(usuarioRepository.save(usuario));
    }

    /** Atualiza apenas os dados basicos de perfil (nome/sobrenome). */
    @Transactional
    public PerfilUsuarioResponse atualizarComoAdmin(UUID usuarioId, AdminUsuarioDtos.AtualizarUsuarioRequest request) {
        Usuario usuario = buscarNaoExcluido(usuarioId);
        usuario.atualizarDadosBasicos(request.nome().trim(), request.sobrenome().trim());
        return PerfilUsuarioResponse.de(usuarioRepository.save(usuario));
    }

    /**
     * Substitui os papeis globais do usuario (o papel base {@code USUARIO} e sempre
     * mantido). Os novos papeis passam a valer nos proximos logins/tokens emitidos.
     */
    @Transactional
    public PerfilUsuarioResponse gerenciarPapeisComoAdmin(UUID usuarioId, AdminUsuarioDtos.GerenciarPapeisRequest request) {
        Usuario usuario = buscarNaoExcluido(usuarioId);
        usuario.substituirPapeisGlobais(request.papeis());
        return PerfilUsuarioResponse.de(usuarioRepository.save(usuario));
    }

    private Usuario buscarNaoExcluido(UUID usuarioId) {
        return usuarioRepository.findByIdAndStatusNot(usuarioId, StatusUsuario.EXCLUIDO)
                .orElseThrow(() -> new UsuarioNaoEncontradaException("Usuario nao encontrado."));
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