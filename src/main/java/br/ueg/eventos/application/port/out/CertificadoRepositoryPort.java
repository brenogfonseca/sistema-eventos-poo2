package br.ueg.eventos.application.port.out;

import java.time.Instant;
import java.util.Optional;

public interface CertificadoRepositoryPort {
    default boolean existePorEvento(Long idEvento) { return false; }
    void registrar(Long idEvento, Long idUsuario, int cargaHorariaMinutos, String arquivoNome);

    void registrarPessoaProgramacao(Long idEvento, Long idPessoa, String papel,
                                    int cargaHorariaMinutos, String arquivoNome);

    RegistroCertificado registrarHistorico(Long idEvento, Long idUsuario, int cargaHorariaMinutos,
                                           String arquivoNome, String codigoVerificacao);

    RegistroCertificado registrarPessoaHistorico(Long idEvento, Long idPessoa, String papel,
                                                  int cargaHorariaMinutos, String arquivoNome,
                                                  String codigoVerificacao);

    Optional<RegistroCertificado> buscarPorCodigo(String codigoVerificacao);
    Optional<RegistroCertificado> buscarPorParticipante(Long idEvento, Long idUsuario);
    Optional<RegistroCertificado> buscarPorPessoaProgramacao(Long idEvento, Long idPessoa, String tipo);
    void registrarResultadoEmail(String codigoVerificacao, String destino, boolean enviado, String erro);

    record RegistroCertificado(Long idEvento, Long idUsuario, Long idPessoaProgramacao,
                               String tipo, int cargaHorariaMinutos, Instant emitidoEm,
                               String codigoVerificacao) { }
}
