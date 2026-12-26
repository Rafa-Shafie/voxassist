package site.rafashafie.voxassist.dominio;

import java.math.BigDecimal;

/** Quanto é investido todo mês: um valor fixo ou uma parte da renda. */
public sealed interface Aporte {

    Dinheiro sobre(Dinheiro renda);

    record Fixo(Dinheiro valor) implements Aporte {
        @Override
        public Dinheiro sobre(Dinheiro renda) {
            return valor;
        }
    }

    record Percentual(BigDecimal percentual) implements Aporte {
        @Override
        public Dinheiro sobre(Dinheiro renda) {
            return renda.porcentagem(percentual);
        }
    }
}
