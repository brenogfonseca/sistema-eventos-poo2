package br.ueg.eventos.application.port.in.frequencia;

import br.ueg.eventos.domain.model.Frequencia;

public interface RegistrarCheckinQrAtividadePort {
    Frequencia executar(String token, Integer idUsuarioAutenticado, String acao);
}
