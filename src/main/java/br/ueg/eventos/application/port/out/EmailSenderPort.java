package br.ueg.eventos.application.port.out;

public interface EmailSenderPort {
    Resultado enviar(String destino, String assunto, String mensagem,
                     String nomeAnexo, byte[] conteudoAnexo);

    record Resultado(boolean enviado, boolean simulado, String detalhe) { }
}
