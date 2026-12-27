package site.rafashafie.voxassist.dominio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * O que a IA separou da frase, sem fazer contas. Nulo quer dizer que a pessoa não disse (spec 004, R1 e R2).
 *
 * @param descricao            só o nome, sem a quantidade: em "duas cadeiras", é "cadeiras"
 * @param preco                o preço dito. Com várias unidades, é o de cada uma (R17)
 * @param valorDaParcela       em "12 vezes de 300 reais", é 300
 * @param parcelas             1 é à vista, e 0 é parcelado sem dizer em quantas vezes (R3)
 * @param precoAVista          só para comparar com o parcelado
 * @param mes                  de 1 a 12
 * @param ano                  só se a pessoa disse o ano em número
 * @param mesesAPartirDeAgora  em "mês que vem", é 1
 * @param anosAPartirDeAgora   em "março do ano que vem", é 1
 * @param quantidade           em "duas cadeiras de 200 reais", é 2
 * @param totalDito            em "duas cadeiras por 400 no total", é 400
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
        Integer anosAPartirDeAgora,
        Integer quantidade,
        BigDecimal totalDito) {

    /** O que perguntar antes de simular, como "o preço". Vazio se já dá para simular. */
    public List<String> oQueFalta() {
        List<String> falta = new ArrayList<>();
        if (descricao == null || descricao.isBlank()) {
            falta.add("o que você quer comprar");
        }
        if (precoDito() == null && valorDaParcela == null && totalDaCompra() == null) {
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

    /** Sem parcelas, o preço à vista sozinho é o próprio preço. */
    private BigDecimal precoDito() {
        return preco == null && aVista() ? precoAVista : preco;
    }

    /** A pessoa falou em parcelar, mas não em quantas vezes. Supor "à vista" contrariaria o que ela disse (R3). */
    private boolean faltaONumeroDeParcelas() {
        if (!aVista()) {
            return parcelas == 0;
        }
        return parcelas == null && valorDaParcela != null || precoAVista != null && haOutroPreco();
    }

    private boolean aVista() {
        return parcelas == null || parcelas == 1;
    }

    /** O preço à vista de cada unidade ou de todas pode repetir o preço ou o total, sem ser outro preço. */
    private boolean haOutroPreco() {
        BigDecimal unidades = BigDecimal.valueOf(quantidade == null ? 1 : quantidade);
        boolean outroPreco = preco != null
                && !iguais(precoAVista, preco) && !iguais(precoAVista, preco.multiply(unidades));
        boolean outroTotal = totalDito != null
                && !iguais(precoAVista, totalDito) && !iguais(precoAVista.multiply(unidades), totalDito);
        return outroPreco || outroTotal;
    }

    private static boolean iguais(BigDecimal um, BigDecimal outro) {
        return um != null && outro != null && um.compareTo(outro) == 0;
    }

    /** Em "12 mil em 10 vezes, ou 10.990 no total à vista", o total dito é o do preço à vista (R17). */
    private BigDecimal totalDaCompra() {
        boolean haPrecoParcelado = preco == null ? valorDaParcela != null : !iguais(preco, totalDito);
        boolean ehDoPrecoAVista =
                temPrecoAVistaParaComparar() && haPrecoParcelado && iguais(precoAVista, totalDito);
        return ehDoPrecoAVista ? null : totalDito;
    }

    /** Só deve ser chamado se não faltar nada. */
    public PedidoDeCompra paraPedido(YearMonth mesAtual) {
        Optional<Dinheiro> aVista = Optional.empty();
        if (temPrecoAVistaParaComparar() && !variasUnidades()) {
            aVista = Optional.of(emReais(precoAVista));
            if (!aVista.get().ehPositivo()) {
                throw new RegraVioladaException("preco", "O preço à vista deve ser maior que zero");
            }
        }
        return new PedidoDeCompra(
                descricaoComQuantidade(), total(), mesDaCompra(mesAtual),
                aVista() ? Optional.empty() : Optional.of(parcelas), aVista);
    }

    /** Para mostrar a conta. Vazio com uma unidade só ou se a pessoa só disse o total ou as parcelas. */
    public Optional<Dinheiro> precoDeCadaUnidade() {
        if (!variasUnidades() || precoDito() == null || repeteOTotal()) {
            return Optional.empty();
        }
        return Optional.of(emReais(precoDito()));
    }

    /** Com várias unidades, o preço à vista não é comparado com o parcelado (R17). */
    public boolean ignoraOPrecoAVista() {
        return variasUnidades() && temPrecoAVistaParaComparar();
    }

    private boolean temPrecoAVistaParaComparar() {
        return !aVista() && precoAVista != null;
    }

    private boolean variasUnidades() {
        return quantidade != null && quantidade > 1;
    }

    /** Em "duas cadeiras por 400 no total", a IA pode informar 400 também como preço. */
    private boolean repeteOTotal() {
        return iguais(precoDito(), totalDaCompra());
    }

    /** Quem escreve a quantidade é o código, porque a IA nem sempre a repete na descrição (R17). */
    private String descricaoComQuantidade() {
        return variasUnidades() ? quantidade + " × " + descricao : descricao;
    }

    /** O total dito ou a conta das unidades ou das parcelas (R2 e R17). Os valores ditos precisam bater. */
    private Dinheiro total() {
        Dinheiro total = totalDaCompra() == null ? null : emReais(totalDaCompra());
        if (precoDito() != null && !repeteOTotal()) {
            Dinheiro dasUnidades = totalDasUnidades();
            if (total != null && !total.equals(dasUnidades)) {
                throw new RegraVioladaException(
                        "preco", "Os valores não batem: as unidades somadas são diferentes do total informado");
            }
            total = dasUnidades;
        }
        if (valorDaParcela == null) {
            return total;
        }
        if (parcelas < 1 || parcelas > Compra.MAXIMO_DE_PARCELAS) {
            throw new RegraVioladaException(
                    "parcelas", "O número de parcelas deve ser de 1 a " + Compra.MAXIMO_DE_PARCELAS);
        }
        Dinheiro parcela = emReais(valorDaParcela);
        if (total == null) {
            // O total também respeita o limite de um preço informado.
            return emReais(parcela.vezes(parcelas).paraReais());
        }
        // Em 1.000 em 3 vezes, a primeira é 333,34 e as outras, 333,33: qualquer uma das duas bate.
        if (!total.dividirEm(parcelas).contains(parcela)) {
            throw new RegraVioladaException(
                    "preco", "Os valores não batem: as parcelas somadas são diferentes do preço informado");
        }
        return total;
    }

    /** Multiplica em BigDecimal, para uma quantidade enorme cair no limite do preço em vez de estourar. */
    private Dinheiro totalDasUnidades() {
        int unidades = quantidade == null ? 1 : quantidade;
        if (unidades < 1) {
            throw new RegraVioladaException("quantidade", "A quantidade deve ser pelo menos 1");
        }
        return emReais(emReais(precoDito()).paraReais().multiply(BigDecimal.valueOf(unidades)));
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
