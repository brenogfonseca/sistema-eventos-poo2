package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.frequencia.BuscarFrequenciaPorIdPort;
import br.ueg.eventos.application.port.in.frequencia.ListarFrequenciasPorInscricaoPort;
import br.ueg.eventos.application.port.in.frequencia.RegistrarPresencaManualPort;
import br.ueg.eventos.application.port.out.InscricaoRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;
import br.ueg.eventos.domain.model.Frequencia;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

public class FrequenciaController {
    private final BuscarFrequenciaPorIdPort buscarPort;
    private final ListarFrequenciasPorInscricaoPort listarPort;
    private final RegistrarPresencaManualPort registrarManualPort;
    private final InscricaoRepositoryPort inscricoes;
    private final EventoAuthorization autorizacao;

    public FrequenciaController(BuscarFrequenciaPorIdPort buscarPort,
                                ListarFrequenciasPorInscricaoPort listarPort,
                                RegistrarPresencaManualPort registrarManualPort,
                                InscricaoRepositoryPort inscricoes,
                                EventoAuthorization autorizacao) {
        this.buscarPort = buscarPort;
        this.listarPort = listarPort;
        this.registrarManualPort = registrarManualPort;
        this.inscricoes = inscricoes;
        this.autorizacao = autorizacao;
    }

    public void registerRoutes(Javalin app) {
        app.post("/frequencias/manual", this::registrarManual);
        app.get("/frequencias/{id}", this::buscarPorId);
        app.get("/inscricoes/{idInscricao}/frequencias", this::listarPorInscricao);
    }

    public static class RegistrarPresencaManualRequest {
        public Long idInscricaoEvento;
        public Long idAtividade;
        public boolean presente;
    }

    private void registrarManual(Context ctx) {
        try {
            RegistrarPresencaManualRequest request = ctx.bodyAsClass(RegistrarPresencaManualRequest.class);
            Integer idResponsavel = extrairResponsavel(ctx);
            Frequencia frequencia = registrarManualPort.executar(
                    request.idInscricaoEvento, request.idAtividade, request.presente, idResponsavel);
            ctx.status(HttpStatus.CREATED).json(frequencia);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | IllegalArgumentException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void buscarPorId(Context ctx) {
        try {
            Frequencia frequencia = buscarPort.executar(Integer.valueOf(ctx.pathParam("id")));
            autorizarConsulta(ctx, (long) frequencia.getIdInscricao());
            ctx.status(HttpStatus.OK).json(frequencia);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | IllegalArgumentException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void listarPorInscricao(Context ctx) {
        try {
            Long idInscricao = Long.valueOf(ctx.pathParam("idInscricao"));
            autorizarConsulta(ctx, idInscricao);
            ctx.status(HttpStatus.OK).json(listarPort.executar(idInscricao));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | IllegalArgumentException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void autorizarConsulta(Context ctx, Long idInscricao) {
        var inscricao = inscricoes.buscarPorId(idInscricao)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Inscrição não encontrada."));
        int executor = autorizacao.usuarioAutenticado(ctx);
        if (!inscricao.getIdUsuario().equals((long) executor) && !autorizacao.ehAdministrador(ctx)) {
            autorizacao.exigirGerenciadorDaAtividade(ctx, inscricao.getIdAtividade());
        }
    }

    private Integer extrairResponsavel(Context ctx) {
        Integer id = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
        if (id == null || id <= 0) throw new AcessoNegadoException("Sessão autenticada obrigatória.");
        return id;
    }
}
