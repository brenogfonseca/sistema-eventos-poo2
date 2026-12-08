package br.ueg.eventos.application.port.out;

import java.time.Instant;

/** Assina e valida os tokens do QR Code da inscrição no evento. */
public interface CheckinQrTokenSignerPort {

    String emitir(Long idInscricaoEvento, Instant expiraEm);

    String emitirAtividade(Long idAtividade, Instant expiraEm);

    DadosToken validar(String token);

    final class DadosToken {
        private final Long idInscricaoEvento;
        private final Instant expiraEm;
        private final String escopo;

        public DadosToken(Long idInscricaoEvento, Instant expiraEm) {
            this(idInscricaoEvento, expiraEm, "EVENTO");
        }

        public DadosToken(Long idInscricaoEvento, Instant expiraEm, String escopo) {
            this.idInscricaoEvento = idInscricaoEvento;
            this.expiraEm = expiraEm;
            this.escopo = escopo;
        }

        public Long getIdInscricaoEvento() {
            return idInscricaoEvento;
        }

        public Instant getExpiraEm() {
            return expiraEm;
        }

        public String getEscopo() { return escopo; }
    }
}
