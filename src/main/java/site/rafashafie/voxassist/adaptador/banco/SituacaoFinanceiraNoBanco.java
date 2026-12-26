package site.rafashafie.voxassist.adaptador.banco;

import org.springframework.stereotype.Repository;
import site.rafashafie.voxassist.aplicacao.SituacaoFinanceiraRepositorio;
import site.rafashafie.voxassist.dominio.SituacaoFinanceira;

@Repository
class SituacaoFinanceiraNoBanco implements SituacaoFinanceiraRepositorio {

    private final SituacaoFinanceiraJpa jpa;

    SituacaoFinanceiraNoBanco(SituacaoFinanceiraJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public SituacaoFinanceira buscar() {
        return jpa.findById(SituacaoFinanceiraEntidade.ID_UNICO)
                .map(SituacaoFinanceiraEntidade::paraDominio)
                .orElse(SituacaoFinanceira.VAZIA);
    }

    @Override
    public void salvar(SituacaoFinanceira situacao) {
        SituacaoFinanceiraEntidade entidade = jpa.findById(SituacaoFinanceiraEntidade.ID_UNICO)
                .orElseGet(SituacaoFinanceiraEntidade::new);
        entidade.atualizarCom(situacao);
        jpa.save(entidade);
    }
}
