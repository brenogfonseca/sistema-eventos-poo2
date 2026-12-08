package br.ueg.eventos.domain.model.politica;

import br.ueg.eventos.domain.model.Frequencia;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class PoliticaFrequenciaUtil {
    private PoliticaFrequenciaUtil() { }

    static String normalizar(String valor) {
        return valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);
    }

    static String prefixo(MetodoIdentificacaoCheckinEnum metodo) {
        return metodo == MetodoIdentificacaoCheckinEnum.QR ? "QR_" : "BUSCA_";
    }

    static boolean temCorrecao(List<Frequencia> historico) {
        return historico != null && historico.stream().anyMatch(m ->
                "CORRECAO_ORGANIZADOR".equalsIgnoreCase(m.getOrigem()));
    }

    static boolean correcaoMaisRecente(List<Frequencia> historico) {
        return historico.stream()
                .filter(m -> "CORRECAO_ORGANIZADOR".equalsIgnoreCase(m.getOrigem()))
                .max(Comparator.comparing(Frequencia::getDataHora)
                        .thenComparing(m -> m.getId() == null ? 0 : m.getId()))
                .orElseThrow().isPresente();
    }

    static boolean temOrigemPresente(List<Frequencia> historico, String... origens) {
        return historico != null && historico.stream().anyMatch(m -> m.isPresente()
                && List.of(origens).stream().anyMatch(o -> o.equalsIgnoreCase(m.getOrigem())));
    }

    static PoliticaFrequencia.Marcacao correcaoOrganizador(String acao) {
        String normalizada = normalizar(acao);
        if (!"PRESENTE".equals(normalizada) && !"AUSENTE".equals(normalizada)) return null;
        return new PoliticaFrequencia.Marcacao("MANUAL", "CORRECAO_ORGANIZADOR",
                "PRESENTE".equals(normalizada));
    }
}
