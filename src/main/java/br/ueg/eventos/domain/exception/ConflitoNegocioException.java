package br.ueg.eventos.domain.exception;

/** Indica conflito de estado ou duplicidade sem violar uma regra de validação básica. */
public class ConflitoNegocioException extends RegraNegocioException {
    public ConflitoNegocioException(String mensagem) { super(mensagem); }
}
