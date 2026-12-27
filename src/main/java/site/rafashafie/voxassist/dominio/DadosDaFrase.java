package site.rafashafie.voxassist.dominio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * O que a IA separou da frase, sem fazer contas. Nulo quer dizer que a pessoa não disse (spec 004, R1 e R2).
 *
 * @param preco                total a pagar na forma escolhida
 * @param valorDaParcela       em "12 vezes de 300 reais", é 300
 * @param precoAVista          só para comparar com o parcelado
 * @param mes                  de 1 a 12
 * @param ano                  só se a pessoa disse o ano em número
 * @param mesesAPartirDeAgora  em "mês que vem", é 1
 * @param anosAPartirDeAgora   em "março do ano que vem", é 1
 */
public record DadosDaFrase(
        String descricao,
        BigDecimal preco,
        BigDecimal valorDaParcela,
        Integer parcelas,
        BigDecimal precoAVista,
        Integer mes,
        Integer ano,
        Integer mesesAPartirDeAgora,
        Integer anosAPartirDeAgora) {

    /** O que perguntar antes de simular, como "o preço". Vazio se já dá para simular. */
    public List<String> oQueFalta() {
        List<String> falta = new ArrayList<>();
        // Sem parcelas, o preço à vista é o próprio preço.
        boolean soPrecoAVista = precoAVista != null && parcelas == null;
        if (preco == null && valorDaParcela == null && !soPrecoAVista) {
            falta.add("o preço");
        }
        if (faltaONumeroDeParcelas()) {
            falta.add("o número de parcelas");
        }
        if ((ano != null || anosAPartirDeAgora != null) && mes == null && mesesAPartirDeAgora == null) {
            falta.add("o mês");
        }
        return List.copyOf(falta);
    }

    /** A pessoa falou em parcelar, mas não em quantas vezes. Supor "à vista" contrariaria o que ela disse (R3). */
    private boolean faltaONumeroDeParcelas() {
        if (parcelas != null) {
            return parcelas == 0;
        }
        boolean outroPrecoAVista = preco != null && precoAVista != null && preco.compareTo(precoAVista) != 0;
        return valorDaParcela != null || outroPrecoAVista;
    }

    /** Só deve ser chamado se não faltar nada. */
    public PedidoDeCompra paraPedido(YearMonth mesAtual) {
        Dinheiro total = total();
        Optional<Dinheiro> aVista = Optional.empty();
        if (total == null) {
            total = emReais(precoAVista);
        } else if (parcelas != null && precoAVista != null) {
            aVista = Optional.of(emReais(precoAVista));
            if (!aVista.get().ehPositivo()) {
                throw new RegraVioladaException("preco", "O preço à vista deve ser maior que zero");
            }
        }
        return new PedidoDeCompra(descricao, total, mesDaCompra(mesAtual), Optional.ofNullable(parcelas), aVista);
    }

    /** O preço dito ou a conta das parcelas (R2). Nulo se só há o preço à vista. */
    private Dinheiro total() {
        Dinheiro informado = preco == null ? null : emReais(preco);
        if (valorDaParcela == null) {
            return informado;
        }
        if (parcelas < 1 || parcelas > Compra.MAXIMO_DE_PARCELAS) {
            throw new RegraVioladaException(
                    "parcelas", "O número de parcelas deve ser de 1 a " + Compra.MAXIMO_DE_PARCELAS);
        }
        Dinheiro parcela = emReais(valorDaParcela);
        if (informado == null) {
            // O total também respeita o limite de um preço informado.
            return emReais(parcela.vezes(parcelas).paraReais());
        }
        // Em 1.000 em 3 vezes, a primeira é 333,34 e as outras, 333,33: qualquer uma das duas bate.
        if (!informado.dividirEm(parcelas).contains(parcela)) {
            throw new RegraVioladaException(
                    "preco", "Os valores não batem: as parcelas somadas são diferentes do preço informado");
        }
        return informado;
    }

    /** Resolve a data a partir do que a pessoa disse (R3 e R4). */
    private YearMonth mesDaCompra(YearMonth mesAtual) {
        if (mes != null && (mes < 1 || mes > 12)) {
            throw new RegraVioladaException("mes", "O mês deve ser de 1 a 12");
        }
        if (negativo(mesesAPartirDeAgora) || negativo(anosAPartirDeAgora)) {
            throw new RegraVioladaException("mes", "A compra não pode ser em um mês que já passou");
        }
        if (mes == null) {
            if (mesesAPartirDeAgora == null) {
                return mesAtual;
            }
            // Em "daqui a 1 ano e 2 meses", os dois contam.
            long anos = anosAPartirDeAgora == null ? 0 : anosAPartirDeAgora;
            exigirAnoValido(mesAtual.getYear() + anos);
            YearMonth resultado = mesAtual.plusYears(anos).plusMonths(mesesAPartirDeAgora);
            exigirAnoValido(resultado.getYear());
            return resultado;
        }
        long anoDaCompra;
        if (ano != null) {
            anoDaCompra = ano;
        } else if (anosAPartirDeAgora != null) {
            anoDaCompra = (long) mesAtual.getYear() + anosAPartirDeAgora;
        } else {
            anoDaCompra = mes < mesAtual.getMonthValue() ? mesAtual.getYear() + 1L : mesAtual.getYear();
        }
        exigirAnoValido(anoDaCompra);
        return YearMonth.of((int) anoDaCompra, mes);
    }

    private static boolean negativo(Integer valor) {
        return valor != null && valor < 0;
    }

    private static void exigirAnoValido(long ano) {
        if (ano < 1 || ano > 9999) {
            throw new RegraVioladaException("mes", "O ano da compra deve ser de 1 a 9999");
        }
    }

    /** Na frase, um valor recusado é sempre um problema no preço. */
    private static Dinheiro emReais(BigDecimal valor) {
        try {
            return Dinheiro.emReais(valor);
        } catch (RegraVioladaException erro) {
            throw new RegraVioladaException("preco", erro.getMessage());
        }
    }
}
