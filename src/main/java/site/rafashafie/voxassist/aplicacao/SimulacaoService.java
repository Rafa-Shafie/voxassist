package site.rafashafie.voxassist.aplicacao;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.Orcamento;
import site.rafashafie.voxassist.dominio.Planejamento;
import site.rafashafie.voxassist.dominio.Simulacao;
import site.rafashafie.voxassist.dominio.SituacaoFinanceira;

/** Junta os dados guardados e entrega ao domínio, que faz a conta. Não salva nada. */
@Service
public class SimulacaoService {

    private final SituacaoFinanceiraRepositorio situacoes;
    private final CompromissoRepositorio compromissos;
    private final CompraRepositorio compras;
    private final Clock relogio;

    public SimulacaoService(
            SituacaoFinanceiraRepositorio situacoes,
            CompromissoRepositorio compromissos,
            CompraRepositorio compras,
            Clock relogio) {
        this.situacoes = situacoes;
        this.compromissos = compromissos;
        this.compras = compras;
        this.relogio = relogio;
    }

    /** @param saldosDesatualizadosDesde preenchido se os saldos são de um mês anterior (spec 003, R4) */
    public record Resposta(Simulacao simulacao, Optional<YearMonth> saldosDesatualizadosDesde) {
    }

    @Transactional(readOnly = true)
    public Resposta simular(Compra compra) {
        SituacaoFinanceira situacao = situacoes.buscar();
        List<String> falta = situacao.oQueFalta();
        if (!falta.isEmpty()) {
            throw new SituacaoIncompletaException(falta);
        }
        YearMonth mesAtual = YearMonth.now(relogio);
        Orcamento orcamento = new Orcamento(
                situacao.renda(),
                compromissos.listar().stream().map(CompromissoCadastrado::compromisso).toList(),
                situacao.gastoVariavel());
        List<Compra> confirmadas = compras.listar().stream().map(CompraConfirmada::compra).toList();
        Planejamento planejamento =
                new Planejamento(mesAtual, orcamento, situacao.saldos().valores(), confirmadas);

        Optional<YearMonth> desatualizados = situacao.saldos().desatualizadosEm(mesAtual)
                ? Optional.of(situacao.saldos().mes())
                : Optional.empty();
        return new Resposta(planejamento.simular(compra), desatualizados);
    }
}
