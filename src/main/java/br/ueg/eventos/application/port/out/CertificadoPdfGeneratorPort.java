package br.ueg.eventos.application.port.out;

import java.time.LocalDateTime;

public interface CertificadoPdfGeneratorPort {
    byte[] gerar(String participante, String evento, double frequenciaPercentual,
                 int frequenciaMinima, int cargaHorariaMinutos, LocalDateTime emitidoEm);

    byte[] gerarParticipante(String participante, String evento, String resumoFrequencia,
                             int cargaHorariaMinutos, LocalDateTime emitidoEm);

    default byte[] gerarParticipante(String participante, String evento, String resumoFrequencia,
                                     int cargaHorariaMinutos, LocalDateTime emitidoEm,
                                     String codigoVerificacao) {
        return gerarParticipante(participante, evento, resumoFrequencia, cargaHorariaMinutos, emitidoEm);
    }

    byte[] gerarProgramacao(String nome, String evento, String papel,
                            int cargaHorariaMinutos, LocalDateTime emitidoEm);

    default byte[] gerarProgramacao(String nome, String evento, String papel,
                                    int cargaHorariaMinutos, LocalDateTime emitidoEm,
                                    String codigoVerificacao) {
        return gerarProgramacao(nome, evento, papel, cargaHorariaMinutos, emitidoEm);
    }
}
