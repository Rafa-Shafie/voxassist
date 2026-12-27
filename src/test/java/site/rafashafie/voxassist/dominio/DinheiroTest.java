package site.rafashafie.voxassist.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DinheiroTest {

    @Test
    @DisplayName("R$ 32,50 entra e sai como R$ 32,50")
    void preservaOValor() {
        Dinheiro valor = Dinheiro.emReais("32.50");

        assertThat(valor.centavos()).isEqualTo(3250);
        assertThat(valor.paraReais()).isEqualByComparingTo("32.50");
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.999", "10.990"})
    @DisplayName("Spec 002, CA13: recusa três casas decimais em vez de arredondar")
    void recusaTresCasasDecimais(String valor) {
        assertThatThrownBy(() -> Dinheiro.emReais(valor))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duas casas decimais");
    }

    @Test
    @DisplayName("Spec 002, CA12: R$ 100,00 em 3 vezes não perde centavos")
    void divideSemPerderCentavos() {
        assertThat(Dinheiro.emReais("100.00").dividirEm(3)).containsExactly(
                Dinheiro.emReais("33.34"),
                Dinheiro.emReais("33.33"),
                Dinheiro.emReais("33.33"));
    }

    @Test
    @DisplayName("Spec 002, R19: precisa de pelo menos uma parcela")
    void recusaZeroParcelas() {
        assertThatThrownBy(() -> Dinheiro.emReais("100.00").dividirEm(0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1000000000000", "-1000000000000", "1E+30", "1E+2147483647"})
    @DisplayName("Spec 004, R5: recusa mais de 12 dígitos inteiros, sem estourar a conta")
    void recusaValorGrandeDemais(String valor) {
        assertThatThrownBy(() -> Dinheiro.emReais(valor))
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("valor"))
                .hasMessageContaining("12 dígitos");
    }

    @Test
    @DisplayName("Spec 004, R5: aceita 12 dígitos inteiros e escala negativa, como 1E+3")
    void aceitaOsLimites() {
        assertThat(Dinheiro.emReais("999999999999.99").centavos()).isEqualTo(99_999_999_999_999L);
        assertThat(Dinheiro.emReais("1E+3")).isEqualTo(Dinheiro.emReais("1000.00"));
    }

    @Test
    @DisplayName("Spec 004, CA3: 12 vezes R$ 300 são R$ 3.600")
    void multiplica() {
        assertThat(Dinheiro.emReais("300.00").vezes(12)).isEqualTo(Dinheiro.emReais("3600.00"));
    }

    @Test
    @DisplayName("Soma e subtrai, inclusive abaixo de zero")
    void somaESubtrai() {
        Dinheiro folga = Dinheiro.emReais("700.00");

        assertThat(folga.mais(Dinheiro.emReais("0.10"))).isEqualTo(Dinheiro.emReais("700.10"));
        assertThat(folga.menos(Dinheiro.emReais("3000.00"))).isEqualTo(Dinheiro.emReais("-2300.00"));
    }
}
