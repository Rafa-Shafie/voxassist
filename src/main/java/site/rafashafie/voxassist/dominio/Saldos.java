package site.rafashafie.voxassist.dominio;

/** O dinheiro livre para gastar e o que já está investido. */
public record Saldos(Dinheiro livre, Dinheiro reserva) {

    public Saldos {
        if (livre.ehNegativo() || reserva.ehNegativo()) {
            throw new RegraVioladaException("saldos", "O saldo livre e a reserva não podem ser negativos");
        }
    }
}
