package site.rafashafie.voxassist.aplicacao;

import java.time.Clock;
import java.time.YearMonth;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.rafashafie.voxassist.dominio.GastoVariavel;
import site.rafashafie.voxassist.dominio.Renda;
import site.rafashafie.voxassist.dominio.Saldos;
import site.rafashafie.voxassist.dominio.SituacaoFinanceira;
import site.rafashafie.voxassist.dominio.SituacaoFinanceira.SaldosInformados;

/** Informar de novo substitui o valor atual (spec 003, R2). */
@Service
@Transactional
public class SituacaoFinanceiraService {

    private final SituacaoFinanceiraRepositorio repositorio;
    private final Clock relogio;

    public SituacaoFinanceiraService(SituacaoFinanceiraRepositorio repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public SituacaoFinanceira consultar() {
        return repositorio.buscar();
    }

    public SituacaoFinanceira informarRenda(Renda renda) {
        return salvar(repositorio.buscar().comRenda(renda));
    }

    public SituacaoFinanceira informarGastoVariavel(GastoVariavel gastoVariavel) {
        return salvar(repositorio.buscar().comGastoVariavel(gastoVariavel));
    }

    public SituacaoFinanceira informarSaldos(Saldos saldos) {
        return salvar(repositorio.buscar().comSaldos(new SaldosInformados(saldos, YearMonth.now(relogio))));
    }

    private SituacaoFinanceira salvar(SituacaoFinanceira situacao) {
        repositorio.salvar(situacao);
        return situacao;
    }
}
