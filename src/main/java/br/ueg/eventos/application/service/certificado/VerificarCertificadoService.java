package br.ueg.eventos.application.service.certificado;

import br.ueg.eventos.application.port.in.certificado.VerificarCertificadoPort;
import br.ueg.eventos.application.port.out.CertificadoRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.PessoaProgramacaoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.model.CodigoVerificacao;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

public final class VerificarCertificadoService implements VerificarCertificadoPort {
    private final CertificadoRepositoryPort certificados;
    private final EventoRepositoryPort eventos;
    private final UsuarioRepositoryPort usuarios;
    private final PessoaProgramacaoRepositoryPort pessoas;

    public VerificarCertificadoService(CertificadoRepositoryPort certificados, EventoRepositoryPort eventos,
            UsuarioRepositoryPort usuarios, PessoaProgramacaoRepositoryPort pessoas) {
        this.certificados = certificados;
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.pessoas = pessoas;
    }

    @Override public Optional<Resultado> executar(String codigoTexto) {
        CodigoVerificacao codigo = new CodigoVerificacao(codigoTexto);
        return certificados.buscarPorCodigo(codigo.valor()).map(registro -> {
            var evento = eventos.buscarPorId(registro.idEvento())
                    .orElseThrow(() -> new IllegalStateException("Evento associado ao certificado não encontrado."));
            String titular;
            if (registro.idUsuario() != null) {
                titular = usuarios.buscarPorId(Math.toIntExact(registro.idUsuario()))
                        .map(u -> u.getNome()).orElse("Titular não localizado");
            } else {
                titular = pessoas.listarPorEvento(registro.idEvento()).stream()
                        .filter(v -> v.pessoa().getId().equals(registro.idPessoaProgramacao()))
                        .map(v -> v.pessoa().getNome()).findFirst().orElse("Titular não localizado");
            }
            LocalDateTime emitidoEm = registro.emitidoEm() == null ? null
                    : LocalDateTime.ofInstant(registro.emitidoEm(), ZoneId.of(evento.getFusoHorario()));
            return new Resultado(titular, evento.getTitulo(), registro.tipo(),
                    registro.cargaHorariaMinutos(), emitidoEm, registro.codigoVerificacao());
        });
    }
}
