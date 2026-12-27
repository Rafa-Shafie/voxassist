package site.rafashafie.voxassist.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static site.rafashafie.voxassist.dominio.CenarioDaSpec.JANEIRO;
import static site.rafashafie.voxassist.dominio.CenarioDaSpec.reais;

import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Os limites de um pedido comum, também no domínio (spec 004, R5). */
class CompraTest {

    @Test
    @DisplayName("Spec 004, R5: a descrição vai até 200 caracteres")
    void limitaADescricao() {
        assertThat(Compra.aVista("a".repeat(200), reais("10.00"), JANEIRO).descricao()).hasSize(200);

        assertThatThrownBy(() -> Compra.aVista("a".repeat(201), reais("10.00"), JANEIRO))
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("descricao"));
    }

    @Test
    @DisplayName("Spec 004, R5: no máximo 420 parcelas, conferidas antes de montar a lista")
    void limitaAsParcelas() {
        assertThat(Compra.parcelada("Casa", reais("4200.00"), JANEIRO, 420).pagamentos()).hasSize(420);

        assertThatThrownBy(() -> Compra.parcelada("Casa", reais("4200.00"), JANEIRO, 421))
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("parcelas"));
        assertThatThrownBy(() -> Compra.parcelada("Casa", reais("4200.00"), JANEIRO, Integer.MAX_VALUE))
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("parcelas"));
        assertThatThrownBy(() -> new Compra("Casa", JANEIRO, Collections.nCopies(421, reais("1.00"))))
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("parcelas"));
    }
}
