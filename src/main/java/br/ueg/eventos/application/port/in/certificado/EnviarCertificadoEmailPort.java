package br.ueg.eventos.application.port.in.certificado;

public interface EnviarCertificadoEmailPort {
    Resultado enviarParticipante(Long idInscricaoEvento, Long idUsuario);
    Resultado enviarPessoaProgramacao(Long idEvento, Long idPessoa, String papel);

    record Resultado(boolean enviado, boolean simulado, String mensagem) { }
}
