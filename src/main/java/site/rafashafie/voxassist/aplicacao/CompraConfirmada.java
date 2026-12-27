package site.rafashafie.voxassist.aplicacao;

import java.time.Instant;
import java.util.UUID;
import site.rafashafie.voxassist.dominio.Compra;

/** @param id o número da simulação que foi confirmada */
public record CompraConfirmada(UUID id, Compra compra, Instant confirmadaEm) {
}
