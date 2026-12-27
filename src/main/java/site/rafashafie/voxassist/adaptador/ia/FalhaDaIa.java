package site.rafashafie.voxassist.adaptador.ia;

import com.google.genai.errors.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import site.rafashafie.voxassist.aplicacao.IaIndisponivelException;

/**
 * As falhas da IA, contadas do mesmo jeito nas três etapas. A pessoa recebe uma explicação sem detalhes, e o log, só
 * a etapa, a classe do erro e o código: a mensagem do provedor pode trazer a frase, o texto falado ou a chave
 * (spec 004, R13, e spec 005, R12).
 */
final class FalhaDaIa {

    private static final Logger LOG = LoggerFactory.getLogger(FalhaDaIa.class);

    private FalhaDaIa() {
    }

    static IaIndisponivelException semChave() {
        return new IaIndisponivelException("A IA está indisponível porque falta configurar a chave. "
                + "O resto da API, como a simulação comum, continua funcionando.");
    }

    /** @param etapa como "na transcrição" */
    static IaIndisponivelException comErro(String etapa, RuntimeException erro) {
        LOG.warn("A IA falhou {}: {}{}", etapa,
                NestedExceptionUtils.getMostSpecificCause(erro).getClass().getName(), codigoDoProvedor(erro));
        return indisponivelAgora();
    }

    /** Quando a IA responde sem erro, mas a resposta não serve. */
    static IaIndisponivelException respostaQueNaoServe(String aviso) {
        LOG.warn(aviso);
        return indisponivelAgora();
    }

    private static IaIndisponivelException indisponivelAgora() {
        return new IaIndisponivelException("A IA está indisponível agora. Tente de novo daqui a pouco. "
                + "O resto da API, como a simulação comum, continua funcionando.");
    }

    /** Como 429, o limite de uso. Vazio se o erro não veio do provedor. */
    private static String codigoDoProvedor(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof ApiException recusa) {
                return ", código " + recusa.code();
            }
        }
        return "";
    }
}
