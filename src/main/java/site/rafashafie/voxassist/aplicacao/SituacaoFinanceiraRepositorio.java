package site.rafashafie.voxassist.aplicacao;

import site.rafashafie.voxassist.dominio.SituacaoFinanceira;

/** Porta de saída: a aplicação diz o que precisa, sem saber que existe um banco. */
public interface SituacaoFinanceiraRepositorio {

    /** Devolve a situação vazia se nada foi informado. */
    SituacaoFinanceira buscar();

    void salvar(SituacaoFinanceira situacao);
}
