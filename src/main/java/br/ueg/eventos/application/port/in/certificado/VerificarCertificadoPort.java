package br.ueg.eventos.application.port.in.certificado;

import java.time.LocalDateTime;
import java.util.Optional;

public interface VerificarCertificadoPort {
    Optional<Resultado> executar(String codigo);

    record Resultado(String titular, String evento, String tipo, int cargaHorariaMinutos,
                     LocalDateTime emitidoEm, String codigoVerificacao) { }
}
