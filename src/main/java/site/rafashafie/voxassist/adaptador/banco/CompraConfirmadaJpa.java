package site.rafashafie.voxassist.adaptador.banco;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface CompraConfirmadaJpa extends JpaRepository<CompraConfirmadaEntidade, UUID> {

    List<CompraConfirmadaEntidade> findAllByOrderByConfirmadaEmAsc();

    /**
     * O próprio banco decide se a compra é nova. Assim, dois cliques simultâneos não criam duas.
     *
     * @return 1 se gravou, 0 se o id já existia
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into compra_confirmada
                (id, descricao, total_centavos, primeiro_pagamento, pagamentos, confirmada_em)
            values (:id, :descricao, :totalCentavos, :primeiroPagamento, :pagamentos, :confirmadaEm)
            on conflict (id) do nothing
            """)
    int inserirSeNova(
            UUID id, String descricao, long totalCentavos,
            LocalDate primeiroPagamento, int pagamentos, Instant confirmadaEm);
}
