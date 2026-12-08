package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.ConflitoNegocioException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;
import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.format.DateTimeParseException;
import java.util.Map;

/** Resposta HTTP uniforme para exceções que escapam dos adaptadores de entrada. */
public final class ApiExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private ApiExceptionHandler() { }

    public static void install(Javalin app) {
        app.exception(Exception.class, ApiExceptionHandler::responder);
    }

    public static void responder(Exception erro, Context ctx) {
        if (erro instanceof AcessoNegadoException) {
            ctx.status(HttpStatus.FORBIDDEN).json(Map.of("erro", mensagem(erro)));
        } else if (erro instanceof RecursoNaoEncontradoException) {
            ctx.status(HttpStatus.NOT_FOUND).json(Map.of("erro", mensagem(erro)));
        } else if (erro instanceof ConflitoNegocioException) {
            ctx.status(HttpStatus.CONFLICT).json(Map.of("erro", mensagem(erro)));
        } else if (erro instanceof RegraNegocioException || erro instanceof IllegalArgumentException
                || erro instanceof DateTimeParseException || erro instanceof BadRequestResponse) {
            ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("erro", mensagem(erro)));
        } else if (erro instanceof IllegalStateException) {
            LOGGER.error("Falha de configuração ou estado da aplicação", erro);
            ctx.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .json(Map.of("erro", "O serviço não está disponível no momento."));
        } else {
            LOGGER.error("Erro inesperado ao processar requisição", erro);
            ctx.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .json(Map.of("erro", "Ocorreu um erro interno. Tente novamente mais tarde."));
        }
    }

    private static String mensagem(Exception erro) {
        return erro.getMessage() == null || erro.getMessage().isBlank()
                ? "Não foi possível processar a solicitação." : erro.getMessage();
    }
}
