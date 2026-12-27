package site.rafashafie.voxassist.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.Month;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.AbstractThrowableAssert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import site.rafashafie.voxassist.dominio.Aporte;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.Compromisso;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.GastoVariavel;
import site.rafashafie.voxassist.dominio.Orcamento;
import site.rafashafie.voxassist.dominio.Planejamento;
import site.rafashafie.voxassist.dominio.RegraVioladaException;
import site.rafashafie.voxassist.dominio.Renda;
import site.rafashafie.voxassist.dominio.Saldos;

/**
 * O comando por voz com uma IA falsa. O comando por texto é o de verdade, e a simulação calcula no cenário
 * fictício da spec 002.
 */
class ComandoPorVozServiceTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final int DEZ_MB = 10 * 1024 * 1024;
    private static final byte[] AUDIO = wav(16);
    private static final byte[] FALADO = {1, 2, 3};
    private static final String TABLET = "E se eu comprar um tablet de 3 mil reais?";
    private static final String COMPUTADOR = "Computador de 12 mil em 10 vezes";

    private final Transcricao transcricao = mock(Transcricao.class);
    private final Voz voz = mock(Voz.class);
    private final Assistente assistente = mock(Assistente.class);
    private final SimulacaoService simulacoes = mock(SimulacaoService.class);
    private final CompraService compras = mock(CompraService.class);
    private final ComandoPorVozService comandos = new ComandoPorVozService(
            transcricao,
            new ComandoService(
                    assistente, simulacoes, compras,
                    Clock.fixed(Instant.parse("2027-01-10T12:00:00Z"), ZoneOffset.UTC)),
            voz);

    @Test
    @DisplayName("CA1: simula o tablet, com a frase transcrita e o áudio da resposta")
    void tabletPorVoz() {
        ouvir(TABLET);
        aIaPedeSimulacao(dados("tablet", "3000", null));
        calcularCom(cenarioDaSpec002());
        aVozFunciona();

        RespostaPorVoz resposta = comandos.executar(AUDIO, true);

        assertThat(resposta.frase()).isEqualTo(TABLET);
        assertThat(resposta.resposta().texto())
                .contains("Em janeiro de 2027, saem R$ 2.300,00 da reserva e restam R$ 300,00.");
        assertThat(resposta.resposta().simulacao()).isPresent();
        assertThat(resposta.audio()).contains(FALADO);
    }

    @Test
    @DisplayName("CA2: sem o preço, pergunta em texto e em voz, sem simular")
    void perguntaOPreco() {
        ouvir("Quero comprar uma bicicleta");
        aIaPedeSimulacao(dados("bicicleta", null, null));
        aVozFunciona();

        RespostaPorVoz resposta = comandos.executar(AUDIO, true);

        assertThat(resposta.resposta().texto()).startsWith("Para simular, preciso saber o preço.");
        assertThat(resposta.audio()).contains(FALADO);
        verify(voz).falar(resposta.resposta().texto());
        verifyNoInteractions(simulacoes);
    }

    @Test
    @DisplayName("Spec 004, CA33 e R18: \"no total à vista\" falado pede para dizer só um, sem escolher a ferramenta")
    void totalColadoEmAVista() {
        String frase = "Duas cadeiras, 360 reais no total à vista";
        ouvir(frase);
        aVozFunciona();

        RespostaPorVoz resposta = comandos.executar(AUDIO, true);

        assertThat(resposta.frase()).isEqualTo(frase);
        assertThat(resposta.resposta().texto()).contains("Diga só um dos dois");
        assertThat(resposta.resposta().simulacao()).isEmpty();
        assertThat(resposta.audio()).contains(FALADO);
        verify(voz).falar(resposta.resposta().texto());
        verifyNoInteractions(assistente, simulacoes);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  \n "})
    @DisplayName("CA3: sem fala, pede para falar de novo, sem voz, e só a transcrição é chamada")
    void semFala(String transcrito) {
        ouvir(transcrito);

        RespostaPorVoz resposta = comandos.executar(AUDIO, true);

        assertThat(resposta.frase()).isEmpty();
        assertThat(resposta.resposta().texto()).contains("Fale de novo");
        assertThat(resposta.resposta().simulacao()).isEmpty();
        assertThat(resposta.resposta().compras()).isEmpty();
        assertThat(resposta.audio()).isEmpty();
        verifyNoInteractions(assistente, simulacoes, compras, voz);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("CA4: áudio nulo ou vazio é recusado sem chamar a IA")
    void recusaAudioVazio(byte[] audio) {
        recusaSemChamarAIa(audio, "vazio");
    }

    @Test
    @DisplayName("CA4: um byte acima de 10 MB é recusado sem chamar a IA")
    void recusaAudioGrande() {
        recusaSemChamarAIa(wav(DEZ_MB + 1), "10 MB");
    }

    @Test
    @DisplayName("CA4: com exatamente 10 MB o áudio é transcrito")
    void aceitaAudioNoLimite() {
        ouvir("");
        byte[] noLimite = wav(DEZ_MB);

        comandos.executar(noLimite, false);

        verify(transcricao).transcrever(noLimite, TipoDeAudio.WAV);
    }

    @Test
    @DisplayName("CA4: um PDF é recusado sem chamar a IA, e a mensagem lista os tipos aceitos")
    void recusaPdf() {
        recusaSemChamarAIa(
                "%PDF-1.7 arquivo".getBytes(StandardCharsets.US_ASCII), "WAV, MP3, M4A, OGG, WebM ou FLAC");
    }

    @Test
    @DisplayName("CA5: transcrição com 501 caracteres é recusada como no comando por texto, com a frase")
    void fraseLonga() {
        String frase = "a".repeat(501);
        ouvir(frase);

        falhaDepoisDeTranscrever(frase)
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("frase"));
        verifyNoInteractions(assistente, voz);
    }

    @Test
    @DisplayName("CA6: a transcrição fora do ar chega sem mudança, e nada mais é chamado")
    void transcricaoForaDoAr() {
        IaIndisponivelException erro = new IaIndisponivelException("A IA está indisponível");
        when(transcricao.transcrever(any(), any())).thenThrow(erro);

        assertThatThrownBy(() -> comandos.executar(AUDIO, true)).isSameAs(erro);
        verifyNoInteractions(assistente, voz);
    }

    @Test
    @DisplayName("CA6: com a escolha da ferramenta fora do ar, o erro leva a frase e não há voz (R14 e R18)")
    void assistenteForaDoAr() {
        ouvir(TABLET);
        IaIndisponivelException erro = new IaIndisponivelException("A IA está indisponível");
        when(assistente.atender(any(), any())).thenThrow(erro);

        falhaDepoisDeTranscrever(TABLET).isSameAs(erro);
        verifyNoInteractions(voz);
    }

    @Test
    @DisplayName("CA7: só a voz fora do ar mantém o texto e a simulação, sem áudio e com um aviso no fim")
    void vozForaDoAr() {
        ouvir(TABLET);
        aIaPedeSimulacao(dados("tablet", "3000", null));
        calcularCom(cenarioDaSpec002());
        String textoSemAviso = comandos.executar(AUDIO, false).resposta().texto();
        when(voz.falar(any())).thenThrow(new IaIndisponivelException("A IA está indisponível"));

        RespostaPorVoz resposta = comandos.executar(AUDIO, true);

        assertThat(resposta.frase()).isEqualTo(TABLET);
        assertThat(resposta.resposta().texto())
                .isEqualTo(textoSemAviso + " Não consegui gerar o áudio desta resposta agora.");
        assertThat(resposta.resposta().simulacao()).isPresent();
        assertThat(resposta.audio()).isEmpty();
    }

    @Test
    @DisplayName("CA7: a consulta com a voz fora do ar mantém as compras confirmadas")
    void vozForaDoArNaConsulta() {
        ouvir("Quais compras já confirmei?");
        aIaPedeConsulta();
        when(voz.falar(any())).thenThrow(new IaIndisponivelException("A IA está indisponível"));

        RespostaPorVoz resposta = comandos.executar(AUDIO, true);

        assertThat(resposta.resposta().compras()).isPresent();
        assertThat(resposta.resposta().texto()).endsWith(" Não consegui gerar o áudio desta resposta agora.");
    }

    @Test
    @DisplayName("CA7: um erro que não é da IA indisponível sobe sem mudança")
    void outroErroDaVozSobe() {
        ouvir("Quais compras já confirmei?");
        aIaPedeConsulta();
        IllegalStateException erro = new IllegalStateException("defeito");
        when(voz.falar(any())).thenThrow(erro);

        assertThatThrownBy(() -> comandos.executar(AUDIO, true)).isSameAs(erro);
    }

    @Test
    @DisplayName("CA8: cada etapa é chamada uma vez, e a voz recebe só o texto a ler")
    void umaChamadaPorEtapa() {
        ouvir(TABLET);
        aIaPedeSimulacao(dados("tablet", "3000", null));
        calcularCom(cenarioDaSpec002());
        aVozFunciona();

        RespostaDoComando resposta = comandos.executar(AUDIO, true).resposta();

        verify(transcricao).transcrever(eq(AUDIO), eq(TipoDeAudio.WAV));
        verify(assistente).atender(eq(TABLET), any());
        verify(voz).falar(resposta.fala());
        verifyNoMoreInteractions(transcricao, assistente, voz);
        // Com um mês só de reserva, a fala não resume nada.
        assertThat(resposta.fala()).isEqualTo(resposta.texto());
    }

    @Test
    @DisplayName("CA9: o texto traz a reserva mês a mês, e a voz diz o total, de março a novembro")
    void reservaResumidaNaVoz() {
        ouvir(COMPUTADOR);
        aIaPedeSimulacao(dados("computador", "12000", 10));
        calcularCom(cenarioDaSpec002());
        aVozFunciona();

        RespostaDoComando resposta = comandos.executar(AUDIO, true).resposta();

        String texto = resposta.texto();
        String total = "No total, saem R$ 3.950,00 da reserva.";
        assertThat(texto).contains(
                "Em março de 2027, saem R$ 300,00 da reserva e restam R$ 3.500,00.",
                "Em novembro de 2027, saem R$ 750,00 da reserva e restam R$ 4.650,00. " + total);
        // O resto da fala é igual ao texto.
        String antes = texto.substring(0, texto.indexOf("Em março de 2027, saem"));
        String depois = texto.substring(texto.indexOf(total) + total.length());
        String falado = antes
                + "No total, saem R$ 3.950,00 da reserva, de março de 2027 a novembro de 2027." + depois;
        assertThat(resposta.fala()).isEqualTo(falado);
        verify(voz).falar(falado);
    }

    @Test
    @DisplayName("CA9: com três meses de reserva, a voz ainda lê mês a mês (R6)")
    void tresMesesDeReserva() {
        RespostaDoComando resposta = parcelarSemFolga(3);

        assertThat(resposta.fala())
                .isEqualTo(resposta.texto())
                .contains("Em fevereiro de 2027, saem", "Em abril de 2027, saem",
                        "No total, saem R$ 1.200,00 da reserva.");
    }

    @Test
    @DisplayName("CA9: com quatro meses de reserva, a voz já resume (R6)")
    void quatroMesesDeReserva() {
        RespostaDoComando resposta = parcelarSemFolga(4);

        assertThat(resposta.texto()).contains("Em fevereiro de 2027, saem", "Em maio de 2027, saem");
        assertThat(resposta.fala())
                .contains("No total, saem R$ 1.200,00 da reserva, de fevereiro de 2027 a maio de 2027.")
                .doesNotContain("Em fevereiro de 2027, saem", "Em maio de 2027, saem", "restam");
    }

    @Test
    @DisplayName("CA10: pedido para confirmar não salva nada, e a voz não lê o endereço da API")
    void confirmarPorVoz() {
        ouvir("Pode confirmar a compra do tablet");
        when(assistente.atender(any(), any())).thenReturn(Optional.empty());
        aVozFunciona();

        RespostaDoComando resposta = comandos.executar(AUDIO, true).resposta();

        assertThat(resposta.texto()).isEqualTo(TextosDoComando.doQueSeiFazer());
        assertThat(resposta.fala())
                .startsWith(resposta.texto().substring(0, resposta.texto().indexOf("Para confirmar")))
                .contains("As instruções para confirmar uma compra estão no texto.")
                .doesNotContain("PUT", "/compras", "{");
        verify(voz).falar(resposta.fala());
        verifyNoInteractions(compras, simulacoes);
    }

    @Test
    @DisplayName("CA11: mostra e lê as compras confirmadas")
    void leAsCompras() {
        ouvir("Quais compras já confirmei?");
        aIaPedeConsulta();
        aVozFunciona();

        RespostaPorVoz resposta = comandos.executar(AUDIO, true);

        String lista = "Compra confirmada: tablet. Total de R$ 3.600,00, "
                + "em 6 pagamentos, de fevereiro de 2027 a julho de 2027.";
        assertThat(resposta.resposta().texto()).isEqualTo(lista);
        assertThat(resposta.resposta().compras()).hasValueSatisfying(lidas -> assertThat(lidas).hasSize(1));
        assertThat(resposta.audio()).contains(FALADO);
        verify(voz).falar(lista);
    }

    @Test
    @DisplayName("CA12: sem dados cadastrados, o erro lista o que falta e leva a frase, sem voz")
    void semDadosCadastrados() {
        ouvir(TABLET);
        aIaPedeSimulacao(dados("tablet", "3000", null));
        SituacaoIncompletaException erro = new SituacaoIncompletaException(List.of("renda"));
        when(simulacoes.simular(any())).thenThrow(erro);

        falhaDepoisDeTranscrever(TABLET).isSameAs(erro);
        verifyNoInteractions(voz);
    }

    @Test
    @DisplayName("CA12: um erro que não é recusa, falta de dados nem IA fora sobe sem mudança")
    void outroErroSobe() {
        ouvir(TABLET);
        IllegalStateException erro = new IllegalStateException("banco fora");
        when(assistente.atender(any(), any())).thenThrow(erro);

        assertThatThrownBy(() -> comandos.executar(AUDIO, true)).isSameAs(erro);
        verifyNoInteractions(voz);
    }

    @Test
    @DisplayName("CA14: sem pedir voz, volta o texto e a simulação, e a voz não é chamada")
    void semPedirVoz() {
        ouvir(COMPUTADOR);
        aIaPedeSimulacao(dados("computador", "12000", 10));
        calcularCom(cenarioDaSpec002());

        RespostaPorVoz resposta = comandos.executar(AUDIO, false);

        assertThat(resposta.frase()).isEqualTo(COMPUTADOR);
        assertThat(resposta.resposta().texto())
                .startsWith("Entendi: computador")
                .doesNotContain("áudio");
        assertThat(resposta.resposta().simulacao()).isPresent();
        assertThat(resposta.audio()).isEmpty();
        verifyNoInteractions(voz);
    }

    @Test
    @DisplayName("CA16: fone de zero reais é recusado apontando o preço, e o erro leva a frase")
    void precoZero() {
        String frase = "Um fone de zero reais";
        ouvir(frase);
        aIaPedeSimulacao(dados("fone", "0", null));

        falhaDepoisDeTranscrever(frase)
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("preco"));
        verifyNoInteractions(simulacoes, voz);
    }

    private void ouvir(String frase) {
        when(transcricao.transcrever(any(), any())).thenReturn(frase);
    }

    private void aVozFunciona() {
        when(voz.falar(any())).thenReturn(FALADO);
    }

    private void aIaPedeSimulacao(DadosDaFrase dados) {
        when(assistente.atender(any(), any())).thenAnswer(chamada ->
                Optional.of(chamada.<Ferramentas>getArgument(1).simularCompra(dados)));
    }

    private void aIaPedeConsulta() {
        when(assistente.atender(any(), any())).thenAnswer(chamada ->
                Optional.of(chamada.<Ferramentas>getArgument(1).consultarCompras()));
        when(compras.listar()).thenReturn(List.of(new CompraConfirmada(
                UUID.randomUUID(),
                Compra.parcelada("tablet", reais("3600.00"), JANEIRO, 6),
                Instant.parse("2027-01-10T12:00:00Z"))));
    }

    private void calcularCom(Planejamento planejamento) {
        when(simulacoes.simular(any())).thenAnswer(chamada -> new SimulacaoService.Resposta(
                planejamento.simular(chamada.<Compra>getArgument(0)), Optional.empty()));
    }

    /** Sem folga no mês, cada parcela sai da reserva: são tantos meses de reserva quantas parcelas. */
    private RespostaDoComando parcelarSemFolga(int parcelas) {
        ouvir("TV de 1.200 em " + parcelas + " vezes");
        aIaPedeSimulacao(dados("TV", "1200", parcelas));
        calcularCom(new Planejamento(
                JANEIRO,
                new Orcamento(
                        new Renda(reais("1000.00"), new Aporte.Fixo(Dinheiro.ZERO)),
                        List.of(),
                        new GastoVariavel(reais("1000.00"), Map.of())),
                new Saldos(Dinheiro.ZERO, reais("5000.00")),
                List.of()));
        aVozFunciona();
        return comandos.executar(AUDIO, true).resposta();
    }

    private void recusaSemChamarAIa(byte[] audio, String naMensagem) {
        assertThatThrownBy(() -> comandos.executar(audio, true))
                .isInstanceOfSatisfying(RegraVioladaException.class, erro -> {
                    assertThat(erro.campo()).isEqualTo("audio");
                    assertThat(erro.getMessage()).contains(naMensagem);
                });
        verifyNoInteractions(transcricao, assistente, voz);
    }

    /** Confere a frase no erro (R18), fora da mensagem (R12), e devolve a causa para o teste conferir. */
    private AbstractThrowableAssert<?, ?> falhaDepoisDeTranscrever(String frase) {
        Throwable erro = catchThrowable(() -> comandos.executar(AUDIO, true));

        assertThat(erro).isInstanceOfSatisfying(ErroDepoisDeTranscreverException.class, depois -> {
            assertThat(depois.frase()).isEqualTo(frase);
            assertThat(depois.getMessage()).doesNotContain(frase);
        });
        return assertThat(erro.getCause());
    }

    private static DadosDaFrase dados(String descricao, String preco, Integer parcelas) {
        return new DadosDaFrase(
                descricao, preco == null ? null : new BigDecimal(preco), null, parcelas,
                null, null, null, null, null, null, null);
    }

    /** Um arquivo com o começo de um WAV e o tamanho pedido. */
    private static byte[] wav(int tamanho) {
        return Arrays.copyOf("RIFF\0\0\0\0WAVE".getBytes(StandardCharsets.US_ASCII), tamanho);
    }

    private static Planejamento cenarioDaSpec002() {
        Orcamento orcamento = new Orcamento(
                new Renda(reais("3000.00"), new Aporte.Fixo(reais("600.00"))),
                List.of(
                        Compromisso.mensal("Contas", reais("900.00"), JANEIRO),
                        Compromisso.mensal("Consultoria", reais("300.00"), JANEIRO).ate(YearMonth.of(2027, 6)),
                        Compromisso.mensal("Academia", reais("150.00"), YearMonth.of(2027, 7))),
                new GastoVariavel(reais("500.00"), Map.of(
                        Month.NOVEMBER, reais("900.00"),
                        Month.DECEMBER, reais("1100.00"))));
        return new Planejamento(JANEIRO, orcamento, new Saldos(Dinheiro.ZERO, reais("2000.00")), List.of());
    }

    private static Dinheiro reais(String valor) {
        return Dinheiro.emReais(valor);
    }
}
