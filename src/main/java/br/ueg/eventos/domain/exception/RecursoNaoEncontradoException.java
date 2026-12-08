package br.ueg.eventos.domain.exception;

/** Indica que a entidade solicitada não existe ou não está disponível. */
public class RecursoNaoEncontradoException extends RuntimeException {
    public RecursoNaoEncontradoException(String mensagem) { super(mensagem); }
}
