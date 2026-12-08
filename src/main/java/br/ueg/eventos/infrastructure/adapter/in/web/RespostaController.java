package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.resposta.AtualizarRespostaPort;
import br.ueg.eventos.application.port.in.resposta.AtualizarRespostaPort.ComandoAtualizarResposta;
import br.ueg.eventos.application.port.in.resposta.BuscarRespostaPort;
import br.ueg.eventos.application.port.in.questionario.ConsultarResultadosQuestionarioPort;
import br.ueg.eventos.application.port.in.resposta.CriarRespostaPort;
import br.ueg.eventos.application.port.in.resposta.CriarRespostaPort.ComandoCriarResposta;
import br.ueg.eventos.application.port.in.resposta.RemoverRespostaPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Resposta;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.util.Optional;

public class RespostaController {

    private final CriarRespostaPort criarRespostaPort;
    private final AtualizarRespostaPort atualizarRespostaPort;
    private final RemoverRespostaPort removerRespostaPort;
    private final ConsultarResultadosQuestionarioPort consultarResultados;
    private final EventoAuthorization autorizacao;

    public RespostaController(
            CriarRespostaPort criarRespostaPort,
            AtualizarRespostaPort atualizarRespostaPort,
            RemoverRespostaPort removerRespostaPort,
            ConsultarResultadosQuestionarioPort consultarResultados,
            EventoAuthorization autorizacao) {
        this.criarRespostaPort = criarRespostaPort;
        this.atualizarRespostaPort = atualizarRespostaPort;
        this.removerRespostaPort = removerRespostaPort;
        this.consultarResultados = consultarResultados;
        this.autorizacao = autorizacao;
    }

    public void registerRoutes(Javalin app) {
        app.post("/respostas", this::criarResposta);
        app.put("/respostas/{id}", this::atualizarResposta);
        app.delete("/respostas/{id}", this::removerResposta);
        app.get("/respostas/questao/{idQuestao}", this::buscarPorQuestao);
        app.get("/respostas/questao/{idQuestao}/minha", this::minhaResposta);
    }

    // DTO para Criação (recebe a questão, usuário e o valor)
    static class CriarRespostaRequest {
        public Long idQuestao;
        public String valor;
    }

    // DTO para Atualização (recebe apenas o valor, pois questão e usuário não mudam)
    static class AtualizarRespostaRequest {
        public String valor;
    }

    private void criarResposta(Context ctx) {
        try {
            CriarRespostaRequest request = ctx.bodyAsClass(CriarRespostaRequest.class);

            ComandoCriarResposta comando = new ComandoCriarResposta(
                request.idQuestao,
                autorizacao.usuarioAutenticado(ctx),
                request.valor
            );

            Resposta respostaCriada = criarRespostaPort.executar(comando);
            ctx.status(HttpStatus.CREATED).json(respostaCriada);

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void atualizarResposta(Context ctx) {
        try {
            Long id = Long.valueOf(ctx.pathParam("id"));
            AtualizarRespostaRequest request = ctx.bodyAsClass(AtualizarRespostaRequest.class);

            ComandoAtualizarResposta comando = new ComandoAtualizarResposta(
                id,
                request.valor,
                autorizacao.usuarioAutenticado(ctx)
            );

            Resposta respostaAtualizada = atualizarRespostaPort.executar(comando);
            ctx.status(HttpStatus.OK).json(respostaAtualizada);

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("ID da resposta inválido.");
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void removerResposta(Context ctx) {
        try {
            Long id = Long.valueOf(ctx.pathParam("id"));
            removerRespostaPort.executar(id, autorizacao.usuarioAutenticado(ctx));
            ctx.status(HttpStatus.NO_CONTENT);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("ID da resposta inválido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void buscarPorQuestao(Context ctx) {
        try {
            Long idQuestao = Long.valueOf(ctx.pathParam("idQuestao"));
            autorizacao.exigirGerenciadorDaQuestao(ctx, idQuestao);
            ctx.status(HttpStatus.OK).json(consultarResultados.executarPorQuestao(idQuestao));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("ID da questão inválido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void minhaResposta(Context ctx) {
        try {
            Long idQuestao = Long.valueOf(ctx.pathParam("idQuestao"));
            Integer idUsuario = autorizacao.usuarioAutenticado(ctx);
            if (idUsuario == null) throw new AcessoNegadoException("É necessário entrar na conta para consultar sua resposta.");
            Optional<Resposta> resposta = consultarResultados.minhaResposta(idQuestao, idUsuario);
            if (resposta.isPresent()) ctx.status(HttpStatus.OK).json(resposta.get());
            else ctx.status(HttpStatus.NO_CONTENT);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException | RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); }
    }

}
