package site.rafashafie.voxassist;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

/** Um relógio que o teste acerta para o mês que quiser. */
class RelogioDeTeste extends Clock {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private Instant agora = Instant.EPOCH;

    void irPara(YearMonth mes) {
        agora = mes.atDay(10).atStartOfDay(FUSO).toInstant();
    }

    @Override
    public Instant instant() {
        return agora;
    }

    @Override
    public ZoneId getZone() {
        return FUSO;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(agora, zone);
    }
}
