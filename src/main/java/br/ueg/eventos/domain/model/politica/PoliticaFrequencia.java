package br.ueg.eventos.domain.model.politica;

import br.ueg.eventos.domain.model.Frequencia;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;

import java.util.List;

/** Regra canônica de registro e consolidação da presença de uma atividade. */
public interface PoliticaFrequencia {
    List<String> acoesPermitidasPortaria();

    Marcacao validarNovaMarcacao(List<Frequencia> historico, String acao,
                                 MetodoIdentificacaoCheckinEnum metodo,
                                 boolean ehOrganizador);

    boolean estaValidada(List<Frequencia> historico);

    record Marcacao(String tipo, String origem, boolean presente) { }
}
