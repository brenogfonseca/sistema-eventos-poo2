package br.ueg.eventos.domain.model.politica;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Frequencia;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;

import java.util.Comparator;
import java.util.List;

public final class PoliticaValidacaoManual implements PoliticaFrequencia {
    @Override public List<String> acoesPermitidasPortaria() { return List.of("PRESENTE"); }

    @Override
    public Marcacao validarNovaMarcacao(List<Frequencia> historico, String acao,
                                        MetodoIdentificacaoCheckinEnum metodo, boolean ehOrganizador) {
        Marcacao correcao = ehOrganizador ? PoliticaFrequenciaUtil.correcaoOrganizador(acao) : null;
        if (correcao != null) return correcao;
        String normalizada = PoliticaFrequenciaUtil.normalizar(acao);
        if (!"PRESENTE".equals(normalizada))
            throw new RegraNegocioException("A equipe pode registrar presença; somente o organizador pode marcar ausência ou corrigir o registro.");
        boolean jaPresente = historico != null && historico.stream().anyMatch(m -> m.isPresente()
                && "MANUAL".equalsIgnoreCase(m.getTipo())
                && !"CORRECAO_ORGANIZADOR".equalsIgnoreCase(m.getOrigem()));
        if (jaPresente) throw new RegraNegocioException("A presença desta atividade já foi registrada.");
        return new Marcacao("MANUAL", PoliticaFrequenciaUtil.prefixo(metodo) + "MANUAL", true);
    }

    @Override
    public boolean estaValidada(List<Frequencia> historico) {
        if (historico == null || historico.isEmpty()) return false;
        if (PoliticaFrequenciaUtil.temCorrecao(historico)) return PoliticaFrequenciaUtil.correcaoMaisRecente(historico);
        return historico.stream().filter(m -> "MANUAL".equalsIgnoreCase(m.getTipo()))
                .max(Comparator.comparing(Frequencia::getDataHora)
                        .thenComparing(m -> m.getId() == null ? 0 : m.getId()))
                .map(Frequencia::isPresente).orElse(false);
    }
}
