package br.ueg.eventos.domain.model.politica;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Frequencia;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;

import java.util.List;

public final class PoliticaCheckinUnico implements PoliticaFrequencia {
    @Override public List<String> acoesPermitidasPortaria() { return List.of("CHECKIN"); }

    @Override
    public Marcacao validarNovaMarcacao(List<Frequencia> historico, String acao,
                                        MetodoIdentificacaoCheckinEnum metodo, boolean ehOrganizador) {
        Marcacao correcao = ehOrganizador ? PoliticaFrequenciaUtil.correcaoOrganizador(acao) : null;
        if (correcao != null) return correcao;
        if (PoliticaFrequenciaUtil.temCorrecao(historico))
            throw new RegraNegocioException("Somente o organizador pode alterar a presença já corrigida.");
        String normalizada = PoliticaFrequenciaUtil.normalizar(acao);
        if (!normalizada.isEmpty() && !"CHECKIN".equals(normalizada))
            throw new RegraNegocioException("Para esta atividade, a ação deve ser CHECKIN.");
        if (historico != null && historico.stream().anyMatch(m -> m.isPresente()
                && "CHECKIN".equalsIgnoreCase(m.getTipo())))
            throw new RegraNegocioException("O check-in desta atividade já foi registrado.");
        return new Marcacao("CHECKIN", PoliticaFrequenciaUtil.prefixo(metodo) + "CHECKIN", true);
    }

    @Override
    public boolean estaValidada(List<Frequencia> historico) {
        if (historico == null || historico.isEmpty()) return false;
        if (PoliticaFrequenciaUtil.temCorrecao(historico)) return PoliticaFrequenciaUtil.correcaoMaisRecente(historico);
        return historico.stream().anyMatch(m -> m.isPresente() && "CHECKIN".equalsIgnoreCase(m.getTipo()));
    }
}
