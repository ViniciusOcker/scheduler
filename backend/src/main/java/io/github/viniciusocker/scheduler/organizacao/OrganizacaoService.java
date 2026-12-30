package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.notificacao.NotificacaoService;
import io.github.viniciusocker.scheduler.notificacao.TipoNotificacao;
import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos.OrganizacaoDetalheResponse;
import io.github.viniciusocker.scheduler.organizacao.evento.OrganizacaoEvento;
import io.github.viniciusocker.scheduler.organizacao.excecao.OperacaoOrganizacaoInvalidaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.OrganizacaoNaoEncontradaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.punicao.PunicaoService;
import io.github.viniciusocker.scheduler.punicao.RestricaoFuncional;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.HistoricoPunicoesResponse;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrganizacaoService {

    public static final int DIAS_VALIDADE_CONVITE = 7;

    private final OrganizacaoRepository organizacaoRepository;
    private final MembroOrganizacaoRepository membroRepository;
    private final ConviteOrganizacaoRepository conviteRepository;
    private final AuditoriaOrganizacaoRepository auditoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PunicaoService punicaoService;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificacaoService notificacaoService;

    @Transactional
    public Organizacao criar(Usuario ator, String nome) {
        punicaoService.validarRestricao(TipoAlvoPunicao.USUARIO, ator.getId(), RestricaoFuncional.CRIAR_ORGANIZACAO);

        String nomeLimpo = validarNome(nome);
        Organizacao org = organizacaoRepository.save(Organizacao.builder()
                .nome(nomeLimpo)
                .dono(ator)
                .build());

        membroRepository.save(MembroOrganizacao.builder()
                .organizacao(org)
                .usuario(ator)
                .papel(PapelOrganizacao.GERENCIA)
                .build());

        publicarEvento(org, ator, TipoAcaoAuditoria.ORGANIZACAO_CRIADA, "Organizacao criada: " + nomeLimpo);
        return org;
    }

    @Transactional
    public Organizacao alterarNome(UUID organizacaoId, Usuario ator, String novoNome) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarApenasDono(org, ator);
        punicaoService.validarRestricao(TipoAlvoPunicao.ORGANIZACAO, org.getId(), RestricaoFuncional.EDITAR_DADOS_ORGANIZACAO);

        String nomeAnterior = org.getNome();
        String nomeLimpo = validarNome(novoNome);
        org.alterarNome(nomeLimpo);
        Organizacao salva = organizacaoRepository.save(org);

        // Inicializa o proxy LAZY do dono dentro da transacao para o DTO
        salva.getDono().getEmail();

        publicarEvento(salva, ator, TipoAcaoAuditoria.NOME_ALTERADO,
                "Nome alterado de '" + nomeAnterior + "' para '" + nomeLimpo + "'");

        notificacaoService.notificarTodosMembros(
                salva.getId(), TipoNotificacao.ORGANIZACAO_RENOMEADA,
                "Organização renomeada",
                "A organização foi renomeada de '" + nomeAnterior + "' para '" + nomeLimpo + "'.",
                null, ator.getId());
        return salva;
    }

    @Transactional
    public ConviteOrganizacao enviarConvite(UUID organizacaoId, Usuario ator, String emailConvidado, PapelOrganizacao papel) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarDonoOuGerencia(org, ator);
        punicaoService.validarRestricao(TipoAlvoPunicao.ORGANIZACAO, org.getId(), RestricaoFuncional.ENVIAR_CONVITES);

        if (papel == null) {
            throw new OperacaoOrganizacaoInvalidaException("O papel do convite e obrigatorio.");
        }

        String emailNorm = normalizarEmail(emailConvidado);

        Optional<Usuario> convidadoExistente = usuarioRepository.findByEmailAndStatusNot(emailNorm, StatusUsuario.EXCLUIDO);
        convidadoExistente.ifPresent(u -> {
            if (membroRepository.existsByOrganizacaoIdAndUsuarioId(org.getId(), u.getId())) {
                throw new OperacaoOrganizacaoInvalidaException("Este usuario ja e membro da organizacao.");
            }
        });

        if (conviteRepository.existsByOrganizacaoIdAndEmailConvidadoAndStatus(org.getId(), emailNorm, StatusConvite.PENDENTE)) {
            throw new OperacaoOrganizacaoInvalidaException("Ja existe um convite pendente para este e-mail.");
        }

        ConviteOrganizacao convite = conviteRepository.save(ConviteOrganizacao.builder()
                .organizacao(org)
                .emailConvidado(emailNorm)
                .papel(papel)
                .convidadoPor(ator)
                .expiraEm(Instant.now().plus(DIAS_VALIDADE_CONVITE, ChronoUnit.DAYS))
                .build());

        org.registrarAtividade();
        organizacaoRepository.save(org);

        publicarEvento(org, ator, TipoAcaoAuditoria.CONVITE_ENVIADO,
                "Convite enviado para " + emailNorm + " com papel " + papel);

        // Notifica o convidado quando ja existe conta com o e-mail informado
        convidadoExistente.ifPresent(convidado ->
                notificacaoService.notificar(
                        convidado.getId(), TipoNotificacao.CONVITE_RECEBIDO,
                        "Convite recebido",
                        "A organização " + org.getNome() + " convidou você para participar com o papel "
                                + papel.rotulo() + ". O convite expira em: " + convite.getExpiraEm() + ".",
                        convite.getId()));
        return convite;
    }

    @Transactional
    public void aceitarConvite(UUID conviteId, Usuario ator) {
        punicaoService.validarRestricao(TipoAlvoPunicao.USUARIO, ator.getId(), RestricaoFuncional.ACEITAR_CONVITES);

        ConviteOrganizacao convite = buscarConvitePendenteDoUsuario(conviteId, ator);
        Organizacao org = convite.getOrganizacao();
        if (!org.estaAtiva()) {
            throw new OperacaoOrganizacaoInvalidaException("A organizacao nao esta ativa.");
        }

        if (membroRepository.existsByOrganizacaoIdAndUsuarioId(org.getId(), ator.getId())) {
            throw new OperacaoOrganizacaoInvalidaException("Voce ja faz parte desta organizacao.");
        }

        convite.aceitar();
        conviteRepository.save(convite);

        membroRepository.save(MembroOrganizacao.builder()
                .organizacao(org)
                .usuario(ator)
                .papel(convite.getPapel())
                .build());

        org.registrarAtividade();
        organizacaoRepository.save(org);

        publicarEvento(org, ator, TipoAcaoAuditoria.CONVITE_ACEITO,
                ator.getEmail() + " aceitou o convite como " + convite.getPapel());
    }

    @Transactional
    public void recusarConvite(UUID conviteId, Usuario ator) {
        ConviteOrganizacao convite = buscarConvitePendenteDoUsuario(conviteId, ator);
        convite.recusar();
        conviteRepository.save(convite);

        publicarEvento(convite.getOrganizacao(), ator, TipoAcaoAuditoria.CONVITE_RECUSADO,
                ator.getEmail() + " recusou o convite.");
    }

    @Transactional
    public void sair(UUID organizacaoId, Usuario ator) {
        Organizacao org = buscarAtiva(organizacaoId);
        if (org.ehDono(ator.getId())) {
            throw new OperacaoOrganizacaoInvalidaException(
                    "O dono nao pode sair da organizacao. Transfira a posse ou exclua a organizacao.");
        }

        MembroOrganizacao membro = membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), ator.getId())
                .orElseThrow(() -> new OperacaoOrganizacaoInvalidaException("Voce nao e membro desta organizacao."));

        membroRepository.delete(membro);
        org.registrarAtividade();
        organizacaoRepository.save(org);

        publicarEvento(org, ator, TipoAcaoAuditoria.MEMBRO_SAIU, ator.getEmail() + " saiu da organizacao.");
    }

    @Transactional
    public Organizacao transferirPosse(UUID organizacaoId, Usuario donoAtual, UUID novoDonoId, String senhaAtual) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarApenasDono(org, donoAtual);
        validarSenha(donoAtual, senhaAtual);

        if (donoAtual.getId().equals(novoDonoId)) {
            throw new OperacaoOrganizacaoInvalidaException("Voce ja e o dono desta organizacao.");
        }

        MembroOrganizacao membroNovoDono = membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), novoDonoId)
                .orElseThrow(() -> new OperacaoOrganizacaoInvalidaException("O novo dono deve ser um membro da organizacao."));

        Usuario novoDono = membroNovoDono.getUsuario();
        if (novoDono.estaExcluido()) {
            throw new OperacaoOrganizacaoInvalidaException("Nao e possivel transferir posse para um usuario excluido.");
        }

        membroNovoDono.alterarPapel(PapelOrganizacao.GERENCIA);
        membroRepository.save(membroNovoDono);

        org.transferirPosse(novoDono);
        Organizacao salva = organizacaoRepository.save(org);

        publicarEvento(salva, donoAtual, TipoAcaoAuditoria.POSSE_TRANSFERIDA,
                "Posse transferida de " + donoAtual.getEmail() + " para " + novoDono.getEmail());

        notificacaoService.notificar(
                novoDonoId, TipoNotificacao.POSSE_TRANSFERIDA,
                "Transferência de posse",
                "Você agora é o dono da organização " + salva.getNome() + ".",
                null);
        notificacaoService.notificar(
                donoAtual.getId(), TipoNotificacao.POSSE_TRANSFERIDA,
                "Transferência de posse",
                "Você deixou de ser dono da organização " + salva.getNome() + ".",
                null);
        return salva;
    }

    @Transactional
    public void excluirLogicamente(UUID organizacaoId, Usuario dono, String senhaAtual) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarApenasDono(org, dono);
        validarSenha(dono, senhaAtual);

        org.excluirLogicamente(Instant.now());
        organizacaoRepository.save(org);

        publicarEvento(org, dono, TipoAcaoAuditoria.EXCLUSAO_LOGICA_SOLICITADA,
                "Exclusao logica solicitada pelo dono. Purga fisica prevista para " + org.getExclusaoFisicaPrevistaPara());

        notificacaoService.notificarTodosMembros(
                org.getId(), TipoNotificacao.ORGANIZACAO_EXCLUIDA,
                "Organização excluída",
                "A organização " + org.getNome() + " foi excluída.",
                null, dono.getId());
    }

    /**
     * A autorizacao (SYSADMIN ou OPERADOR) e feita pelo {@code SecurityConfig}
     * em {@code POST /admin/organizacoes/*}{@code /restaurar}; aqui ficam apenas
     * as regras de dominio da restauracao.
     */
    @Transactional
    public Organizacao restaurarComoAdmin(UUID organizacaoId, Usuario admin) {
        Organizacao org = organizacaoRepository.findById(organizacaoId)
                .orElseThrow(() -> new OrganizacaoNaoEncontradaException("Organizacao nao encontrada."));

        if (!org.estaExcluida()) {
            throw new OperacaoOrganizacaoInvalidaException("Apenas organizacoes excluidas podem ser restauradas.");
        }

        if (org.getExclusaoFisicaPrevistaPara() != null && !Instant.now().isBefore(org.getExclusaoFisicaPrevistaPara())) {
            throw new OperacaoOrganizacaoInvalidaException("Prazo de 30 dias para restauracao ja expirou.");
        }

        org.restaurar();
        Organizacao salva = organizacaoRepository.save(org);

        // Inicializa o proxy LAZY do dono dentro da transacao para o DTO
        salva.getDono().getEmail();

        publicarEvento(salva, admin, TipoAcaoAuditoria.EXCLUSAO_REVERTIDA_ADMIN,
                "Exclusao logica revertida pelo administrador " + admin.getEmail());

        notificacaoService.notificarOrganizacao(
                salva.getId(), TipoNotificacao.ORGANIZACAO_RESTAURADA,
                "Organização restaurada",
                "A organização " + salva.getNome() + " foi restaurada pela administração.",
                null);
        return salva;
    }

    @Transactional(readOnly = true)
    public List<AuditoriaOrganizacao> listarAuditoria(UUID organizacaoId, Usuario ator) {
        Organizacao org = organizacaoRepository.findById(organizacaoId)
                .orElseThrow(() -> new OrganizacaoNaoEncontradaException("Organizacao nao encontrada."));

        if (!ator.podeAuditarGlobalmente()) {
            validarDonoOuGerencia(org, ator);
        }

        return auditoriaRepository.findByOrganizacaoIdOrderByCriadoEmDesc(org.getId());
    }

    /**
     * Historico de punicoes da organizacao + contagem de strikes, seguindo a mesma
     * regra de acesso da auditoria: dono/gerencia da organizacao ou administradores
     * globais (SYSADMIN/OPERADOR/AUDITOR).
     */
    @Transactional(readOnly = true)
    public HistoricoPunicoesResponse listarPunicoesOrganizacao(UUID organizacaoId, Usuario ator) {
        Organizacao org = organizacaoRepository.findById(organizacaoId)
                .orElseThrow(() -> new OrganizacaoNaoEncontradaException("Organizacao nao encontrada."));

        if (!ator.podeAuditarGlobalmente()) {
            validarDonoOuGerencia(org, ator);
        }

        return HistoricoPunicoesResponse.de(
                punicaoService.contarStrikes(TipoAlvoPunicao.ORGANIZACAO, org.getId()),
                punicaoService.listarHistorico(TipoAlvoPunicao.ORGANIZACAO, org.getId()));
    }

    /**
     * Renomeacao pela administracao global (IAM embutido temporario). Diferente de
     * {@link #alterarNome}: nao ha verificacao de dono (acao administrativa
     * autorizada pelo {@code SecurityConfig} em {@code PATCH
     * /admin/organizacoes/{id}}), mas a validacao de nome e a auditoria
     * ({@code NOME_ALTERADO}) sao preservadas. Nao ha endpoint de exclusao de
     * organizacoes por decisao de escopo.
     */
    @Transactional
    public Organizacao renomearComoAdmin(UUID organizacaoId, String novoNome, Usuario admin) {
        Organizacao org = buscarAtiva(organizacaoId);
        String nomeAnterior = org.getNome();
        String nomeLimpo = validarNome(novoNome);

        org.alterarNome(nomeLimpo);
        Organizacao salva = organizacaoRepository.save(org);

        // Inicializa o proxy LAZY do dono dentro da transacao para o DTO
        salva.getDono().getEmail();

        publicarEvento(salva, admin, TipoAcaoAuditoria.NOME_ALTERADO,
                "Nome alterado de '" + nomeAnterior + "' para '" + nomeLimpo
                        + "' pela administracao global");

        notificacaoService.notificarTodosMembros(
                salva.getId(), TipoNotificacao.ORGANIZACAO_RENOMEADA,
                "Organização renomeada",
                "A organização foi renomeada de '" + nomeAnterior + "' para '" + nomeLimpo
                        + "' pela administração global.",
                null, admin.getId());
        return salva;
    }

    /**
     * O acesso a esta listagem (SYSADMIN, OPERADOR ou AUDITOR) e garantido pelo
     * {@code SecurityConfig} em {@code GET /admin/organizacoes}.
     */
    @Transactional(readOnly = true)
    public Page<Organizacao> listarTodasComoAdmin(
            String nome,
            StatusOrganizacao status,
            Pageable pageable) {
        String nomeFiltro = (nome == null || nome.isBlank()) ? null : nome.trim();
        return organizacaoRepository.buscarTodasComFiltros(nomeFiltro, status, pageable);
    }

    @Transactional(readOnly = true)
    public OrganizacaoDetalheResponse buscarDetalhes(UUID organizacaoId, Usuario ator) {
        Organizacao org = buscarAtiva(organizacaoId);
        MembroOrganizacao membro = membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), ator.getId())
                .orElseThrow(() -> new PermissaoOrganizacaoNegadaException("Voce nao pertence a esta organizacao."));
        org.getDono().getEmail();
        return OrganizacaoDetalheResponse.de(org, membro, ator.getId());
    }

    @Transactional(readOnly = true)
    public Page<MembroOrganizacao> listarMinhasOrganizacoes(
            Usuario usuario, String nome, PapelOrganizacao papel, Pageable pageable) {
        return membroRepository.buscarMinhasOrganizacoes(
                usuario.getId(), StatusOrganizacao.ATIVA, normalizarTermo(nome), papel, pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<MembroOrganizacao> listarMembros(
            UUID organizacaoId, Usuario ator, String termo, PapelOrganizacao papel, Pageable pageable) {
        Organizacao org = buscarAtiva(organizacaoId);
        if (!membroRepository.existsByOrganizacaoIdAndUsuarioId(org.getId(), ator.getId())
                && !ator.podeAuditarGlobalmente()) {
            throw new PermissaoOrganizacaoNegadaException("Voce nao pertence a esta organizacao.");
        }
        return membroRepository.buscarMembrosDaOrganizacao(
                org.getId(), normalizarTermo(termo), papel, pageable
        );
    }

    @Transactional
    public MembroOrganizacao alterarPapelMembro(
            UUID organizacaoId, UUID membroUsuarioId, PapelOrganizacao novoPapel, Usuario ator) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarDonoOuGerencia(org, ator);

        if (novoPapel == null) {
            throw new OperacaoOrganizacaoInvalidaException("O novo papel e obrigatorio.");
        }
        if (org.ehDono(membroUsuarioId)) {
            throw new OperacaoOrganizacaoInvalidaException("Nao e possivel alterar o papel do dono da organizacao.");
        }

        MembroOrganizacao membro = membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), membroUsuarioId)
                .orElseThrow(() -> new OperacaoOrganizacaoInvalidaException("Membro nao encontrado nesta organizacao."));

        PapelOrganizacao papelAnterior = membro.getPapel();
        membro.alterarPapel(novoPapel);
        MembroOrganizacao salvo = membroRepository.save(membro);

        salvo.getUsuario().getEmail();
        salvo.getOrganizacao().getDono().getId();

        org.registrarAtividade();
        organizacaoRepository.save(org);

        publicarEvento(org, ator, TipoAcaoAuditoria.PAPEL_MEMBRO_ALTERADO,
                "Papel de " + salvo.getUsuario().getEmail() + " alterado de " + papelAnterior + " para " + novoPapel);

        notificacaoService.notificar(
                membroUsuarioId, TipoNotificacao.PAPEL_ALTERADO,
                "Papel atualizado",
                "Seu papel na organização " + org.getNome() + " mudou de "
                        + papelAnterior.rotulo() + " para " + novoPapel.rotulo() + ".",
                null);
        return salvo;
    }

    @Transactional
    public void removerMembro(UUID organizacaoId, UUID membroUsuarioId, Usuario ator) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarDonoOuGerencia(org, ator);

        if (org.ehDono(membroUsuarioId)) {
            throw new OperacaoOrganizacaoInvalidaException("Nao e possivel remover o dono da organizacao.");
        }
        if (ator.getId().equals(membroUsuarioId)) {
            throw new OperacaoOrganizacaoInvalidaException("Use a opcao de sair da organizacao para se remover.");
        }

        MembroOrganizacao membro = membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), membroUsuarioId)
                .orElseThrow(() -> new OperacaoOrganizacaoInvalidaException("Membro nao encontrado nesta organizacao."));

        String emailRemovido = membro.getUsuario().getEmail();
        membroRepository.delete(membro);

        org.registrarAtividade();
        organizacaoRepository.save(org);

        publicarEvento(org, ator, TipoAcaoAuditoria.MEMBRO_REMOVIDO,
                emailRemovido + " foi removido da organizacao.");

        notificacaoService.notificar(
                membroUsuarioId, TipoNotificacao.MEMBRO_REMOVIDO,
                "Remoção da organização",
                "Você foi removido da organização " + org.getNome() + " por " + ator.getEmail() + ".",
                null);
    }

    @Transactional(readOnly = true)
    public List<ConviteOrganizacao> listarMeusConvitesPendentes(Usuario ator) {
        List<ConviteOrganizacao> convites = conviteRepository.findByEmailConvidadoAndStatusAndOrganizacaoStatus(
                normalizarEmail(ator.getEmail()), StatusConvite.PENDENTE, StatusOrganizacao.ATIVA
        );
        convites.forEach(c -> c.getOrganizacao().getNome());
        return convites;
    }

    @Transactional(readOnly = true)
    public Page<ConviteOrganizacao> listarConvitesDaOrganizacao(
            UUID organizacaoId, Usuario ator, StatusConvite status, Pageable pageable) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarDonoOuGerencia(org, ator);
        return conviteRepository.buscarPorOrganizacaoEStatus(org.getId(), status, pageable);
    }

    @Transactional
    public void cancelarConvite(UUID organizacaoId, UUID conviteId, Usuario ator) {
        Organizacao org = buscarAtiva(organizacaoId);
        validarDonoOuGerencia(org, ator);

        ConviteOrganizacao convite = conviteRepository.findById(conviteId)
                .orElseThrow(() -> new OperacaoOrganizacaoInvalidaException("Convite nao encontrado."));

        if (!convite.getOrganizacao().getId().equals(org.getId())) {
            throw new OperacaoOrganizacaoInvalidaException("Este convite nao pertence a esta organizacao.");
        }
        if (convite.getStatus() != StatusConvite.PENDENTE) {
            throw new OperacaoOrganizacaoInvalidaException("Apenas convites pendentes podem ser cancelados.");
        }

        convite.cancelar();
        conviteRepository.save(convite);

        publicarEvento(org, ator, TipoAcaoAuditoria.CONVITE_CANCELADO,
                "Convite para " + convite.getEmailConvidado() + " foi cancelado.");
    }

    private String normalizarTermo(String termo) {
        if (termo == null || termo.isBlank()) {
            return null;
        }
        return termo.trim();
    }

    private Organizacao buscarAtiva(UUID organizacaoId) {
        return organizacaoRepository.findByIdAndStatusNot(organizacaoId, StatusOrganizacao.EXCLUIDA)
                .orElseThrow(() -> new OrganizacaoNaoEncontradaException("Organizacao nao encontrada ou excluida."));
    }

    private ConviteOrganizacao buscarConvitePendenteDoUsuario(UUID conviteId, Usuario ator) {
        ConviteOrganizacao convite = conviteRepository.findById(conviteId)
                .orElseThrow(() -> new OperacaoOrganizacaoInvalidaException("Convite nao encontrado."));

        if (!convite.getEmailConvidado().equalsIgnoreCase(ator.getEmail())) {
            throw new PermissaoOrganizacaoNegadaException("Este convite nao pertence ao seu e-mail.");
        }

        if (convite.getStatus() != StatusConvite.PENDENTE) {
            throw new OperacaoOrganizacaoInvalidaException("Este convite nao esta mais pendente.");
        }

        if (convite.estaExpirado(Instant.now())) {
            convite.marcarComoExpirado();
            conviteRepository.save(convite);
            throw new OperacaoOrganizacaoInvalidaException("Este convite esta expirado.");
        }

        return convite;
    }

    private void validarApenasDono(Organizacao org, Usuario ator) {
        if (!org.ehDono(ator.getId())) {
            throw new PermissaoOrganizacaoNegadaException("Apenas o dono da organizacao pode executar esta acao.");
        }
    }

    private void validarDonoOuGerencia(Organizacao org, Usuario ator) {
        if (org.ehDono(ator.getId())) {
            return;
        }
        MembroOrganizacao membro = membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), ator.getId())
                .orElseThrow(() -> new PermissaoOrganizacaoNegadaException("Voce nao pertence a esta organizacao."));
        if (membro.getPapel() != PapelOrganizacao.GERENCIA) {
            throw new PermissaoOrganizacaoNegadaException("Apenas dono ou gerencia podem executar esta acao.");
        }
    }

    private void validarSenha(Usuario usuario, String senhaInformada) {
        if (senhaInformada == null || !passwordEncoder.matches(senhaInformada, usuario.getSenhaHash())) {
            throw new PermissaoOrganizacaoNegadaException("Senha atual incorreta.");
        }
    }

    private String validarNome(String nome) {
        if (nome == null) {
            throw new OperacaoOrganizacaoInvalidaException("O nome da organizacao deve ter ao menos 2 caracteres.");
        }
        return nome.trim();
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void publicarEvento(Organizacao org, Usuario ator, TipoAcaoAuditoria acao, String detalhes) {
        String snapshot = ator.getNome() + " " + ator.getSobrenome() + " (" + ator.getEmail() + ")";
        eventPublisher.publishEvent(new OrganizacaoEvento(org, ator.getId(), snapshot, acao, detalhes));
    }
}