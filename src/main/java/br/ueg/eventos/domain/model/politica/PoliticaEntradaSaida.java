package br.ueg.eventos.domain.model.politica;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Frequencia;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;

import java.util.List;

public final class PoliticaEntradaSaida implements PoliticaFrequencia {
    @Override public List<String> acoesPermitidasPortaria() { return List.of("ENTRADA", "SAIDA"); }

    @Override
    public Marcacao validarNovaMarcacao(List<Frequencia> historico, String acao,
                                        MetodoIdentificacaoCheckinEnum metodo, boolean ehOrganizador) {
        Marcacao correcao = ehOrganizador ? PoliticaFrequenciaUtil.correcaoOrganizador(acao) : null;
        if (correcao != null) return correcao;
        if (PoliticaFrequenciaUtil.temCorrecao(historico))
            throw new RegraNegocioException("Somente o organizador pode alterar a presença já corrigida.");
        String normalizada = PoliticaFrequenciaUtil.normalizar(acao);
        boolean entrada = PoliticaFrequenciaUtil.temOrigemPresente(historico, "QR_ENTRADA", "BUSCA_ENTRADA");
        boolean saida = PoliticaFrequenciaUtil.temOrigemPresente(historico, "QR_SAIDA", "BUSCA_SAIDA");
        if ("ENTRADA".equals(normalizada)) {
            if (entrada || saida) throw new RegraNegocioException("A entrada desta atividade já foi registrada.");
        } else if ("SAIDA".equals(normalizada)) {
            if (!entrada) throw new RegraNegocioException("Registre a entrada antes da saída.");
            if (saida) throw new RegraNegocioException("A saída desta atividade já foi registrada.");
        } else {
            throw new RegraNegocioException("Escolha ENTRADA ou SAIDA para esta atividade.");
        }
        return new Marcacao(normalizada, PoliticaFrequenciaUtil.prefixo(metodo) + normalizada, true);
    }

    @Override
    public boolean estaValidada(List<Frequencia> historico) {
        if (historico == null || historico.isEmpty()) return false;
        if (PoliticaFrequenciaUtil.temCorrecao(historico)) return PoliticaFrequenciaUtil.correcaoMaisRecente(historico);
        return PoliticaFrequenciaUtil.temOrigemPresente(historico, "QR_ENTRADA", "BUSCA_ENTRADA")
                && PoliticaFrequenciaUtil.temOrigemPresente(historico, "QR_SAIDA", "BUSCA_SAIDA");
    }
}
