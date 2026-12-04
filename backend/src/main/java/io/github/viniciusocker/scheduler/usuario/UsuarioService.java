package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.*;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import io.github.viniciusocker.scheduler.usuario.excecao.UsuarioInativoOuBloqueadoException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public PerfilUsuarioResponse registrar(RegistrarUsuarioRequest request) {
        String emailNormalizado = request.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmail(emailNormalizado)) {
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

    @Transactional(readOnly = true)
    public TokenResponse autenticar(LoginRequest request) {
        String emailNormalizado = request.email().trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByEmail(emailNormalizado)
                .orElseThrow(CredenciaisInvalidasException::new);

        if (!passwordEncoder.matches(request.senha(), usuario.getSenhaHash())) {
            throw new CredenciaisInvalidasException();
        }

        if (!usuario.estaAtivo()) {
            throw new UsuarioInativoOuBloqueadoException();
        }

        String token = jwtService.gerarToken(usuario.getId(), usuario.getEmail());
        return new TokenResponse(token, jwtService.getExpiracaoSegundos());
    }

    public PerfilUsuarioResponse buscarPerfil(Usuario usuarioAutenticado) {
        return PerfilUsuarioResponse.de(usuarioAutenticado);
    }
}