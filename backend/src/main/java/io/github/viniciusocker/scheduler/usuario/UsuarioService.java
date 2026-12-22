package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.LoginRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.RegistrarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.TokenResponse;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import lombok.RequiredArgsConstructor;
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

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}