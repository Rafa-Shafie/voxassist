package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.constraints.NotNull;
import java.time.YearMonth;

record EncerramentoRequest(@NotNull YearMonth ultimoMesPago) {
}
