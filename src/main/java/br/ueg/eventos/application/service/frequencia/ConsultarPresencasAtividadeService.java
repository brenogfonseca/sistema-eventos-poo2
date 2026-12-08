package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.in.frequencia.ConsultarPresencasAtividadePort;
import br.ueg.eventos.application.port.in.frequencia.RegistrarCheckinPorInscricaoPort;
import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.ParticipanteCheckinRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoColaboradorRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoOrganizadorRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;
import br.ueg.eventos.domain.model.Cpf;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;
import br.ueg.eventos.domain.model.Perfil;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Centraliza autorização, política de presença e leitura em lote do painel de frequência. */
public final class ConsultarPresencasAtividadeService implements ConsultarPresencasAtividadePort {
    private static final DateTimeFormatter FORMATO_LOCAL = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private final AtividadeRepositoryPort atividades;
    private final EventoRepositoryPort eventos;
    private final UsuarioRepositoryPort usuarios;
    private final VinculoOrganizadorRepositoryPort organizadores;
    private final VinculoColaboradorRepositoryPort colaboradores;
    private final ParticipanteCheckinRepositoryPort participantes;
    private final RegistrarCheckinPorInscricaoPort registrarCheckin;

    public ConsultarPresencasAtividadeService(AtividadeRepositoryPort atividades,
            EventoRepositoryPort eventos, UsuarioRepositoryPort usuarios,
            VinculoOrganizadorRepositoryPort organizadores,
            VinculoColaboradorRepositoryPort colaboradores,
            ParticipanteCheckinRepositoryPort participantes,
            RegistrarCheckinPorInscricaoPort registrarCheckin) {
        this.atividades = atividades;
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.organizadores = organizadores;
        this.colaboradores = colaboradores;
        this.participantes = participantes;
        this.registrarCheckin = registrarCheckin;
    }

    @Override
    public List<Participante> listar(Long idAtividade, Integer idExecutor) {
        var atividade = carregarAtividade(idAtividade);
        Integer executor = exigirOrganizador(atividade.getEventoId(), idExecutor);
        var evento = eventos.buscarPorId(atividade.getEventoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        ZoneId fuso = ZoneId.of(evento.getFusoHorario());
        return participantes.listarPorAtividade(idAtividade).stream().map(item -> {
            var historico = item.marcacoes().stream().map(marcacao -> new Marcacao(
                    FORMATO_LOCAL.format(marcacao.getDataHora().atZone(fuso)), marcacao.getOrigem(),
                    marcacao.getIdResponsavel(), marcacao.isPresente(), marcacao.getTipo())).toList();
            boolean presente = atividade.getTipoFrequencia() != null
                    && atividade.getTipoFrequencia().politica().estaValidada(item.marcacoes());
            return new Participante(item.idInscricaoEvento(), item.nome(), mascarar(item.cpf()),
                    presente, historico);
        }).toList();
    }

    @Override
    public List<ParticipanteEncontrado> buscar(Long idAtividade, String termo, Integer idExecutor) {
        var atividade = carregarAtividade(idAtividade);
        exigirValidador(idAtividade, atividade.getEventoId(), idExecutor);
        if (atividade.getMetodoIdentificacaoCheckin() != MetodoIdentificacaoCheckinEnum.NOME_CPF) {
            throw new RegraNegocioException("A atividade está configurada para identificação por QR Code.");
        }
        String texto = normalizarNome(termo);
        String cpf = termo == null ? "" : termo.replaceAll("\\D", "");
        if (texto.length() < 2 && cpf.length() < 4) return List.of();
        return participantes.buscarPorNomeOuCpf(idAtividade, texto, cpf, 25).stream()
                .map(item -> new ParticipanteEncontrado(item.idInscricaoEvento(), item.nome(), mascarar(item.cpf())))
                .toList();
    }

    @Override
    public br.ueg.eventos.domain.model.Frequencia registrar(Long idAtividade,
            Long idInscricaoEvento, String acao, Integer idExecutor) {
        var atividade = carregarAtividade(idAtividade);
        exigirValidador(idAtividade, atividade.getEventoId(), idExecutor);
        return registrarCheckin.executar(idInscricaoEvento, idAtividade, acao, idExecutor);
    }

    private br.ueg.eventos.domain.model.Atividade carregarAtividade(Long idAtividade) {
        if (idAtividade == null || idAtividade <= 0) throw new RegraNegocioException("Informe uma atividade válida.");
        return atividades.buscarPorId(idAtividade)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atividade não encontrada."));
    }

    private Integer exigirOrganizador(Long idEvento, Integer idExecutor) {
        var executor = usuarioExecutor(idExecutor);
        if (executor.getPerfil() == Perfil.ADMINISTRADOR) return executor.getId();
        try {
            if (organizadores.buscarPorUsuarioEEvento(executor.getId(), Math.toIntExact(idEvento)).isPresent()) {
                return executor.getId();
            }
        } catch (ArithmeticException ignorado) { }
        throw new AcessoNegadoException("Somente organizadores podem consultar a lista completa de participantes.");
    }

    private void exigirValidador(Long idAtividade, Long idEvento, Integer idExecutor) {
        var executor = usuarioExecutor(idExecutor);
        if (executor.getPerfil() == Perfil.ADMINISTRADOR) return;
        try {
            if (organizadores.buscarPorUsuarioEEvento(executor.getId(), Math.toIntExact(idEvento)).isPresent()) return;
        } catch (ArithmeticException ignorado) { }
        if (colaboradores.estaVinculado(executor.getId(), idAtividade)) return;
        throw new AcessoNegadoException("Você não está autorizado a validar participantes desta atividade.");
    }

    private br.ueg.eventos.domain.model.Usuario usuarioExecutor(Integer idExecutor) {
        if (idExecutor == null || idExecutor <= 0) throw new AcessoNegadoException("Sessão autenticada obrigatória.");
        return usuarios.buscarPorId(idExecutor)
                .orElseThrow(() -> new AcessoNegadoException("Usuário autenticado não encontrado."));
    }

    private String mascarar(String cpf) {
        Cpf cpfValidado = Cpf.opcional(cpf);
        return cpfValidado == null ? "CPF não cadastrado" : cpfValidado.mascarado();
    }

    private String normalizarNome(String valor) {
        if (valor == null) return "";
        return java.text.Normalizer.normalize(valor.trim().toLowerCase(Locale.ROOT),
                java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
