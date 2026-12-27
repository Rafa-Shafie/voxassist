package site.rafashafie.voxassist.adaptador.web;

import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import site.rafashafie.voxassist.aplicacao.CompromissoNaoEncontradoException;
import site.rafashafie.voxassist.aplicacao.ConfirmacaoDivergenteException;
import site.rafashafie.voxassist.aplicacao.ErroDepoisDeTranscreverException;
import site.rafashafie.voxassist.aplicacao.IaIndisponivelException;
import site.rafashafie.voxassist.aplicacao.SituacaoIncompletaException;
import site.rafashafie.voxassist.dominio.RegraVioladaException;

/** Todo erro sai no mesmo formato: ProblemDetail, da RFC 9457. */
@RestControllerAdvice
class TratamentoDeErros extends ResponseEntityExceptionHandler {

    record ErroDeCampo(String campo, String mensagem) {
    }

    @ExceptionHandler
    ProblemDetail regraViolada(RegraVioladaException erro) {
        ProblemDetail problema = problema(HttpStatus.UNPROCESSABLE_CONTENT, "Dado recusado", erro.getMessage());
        problema.setProperty("erros", List.of(new ErroDeCampo(erro.campo(), erro.getMessage())));
        return problema;
    }

    @ExceptionHandler
    ProblemDetail situacaoIncompleta(SituacaoIncompletaException erro) {
        ProblemDetail problema = problema(HttpStatus.CONFLICT, "Faltam dados", erro.getMessage());
        problema.setProperty("falta", erro.falta());
        return problema;
    }

    @ExceptionHandler
    ProblemDetail confirmacaoDivergente(ConfirmacaoDivergenteException erro) {
        return problema(HttpStatus.CONFLICT, "Simulação já confirmada", erro.getMessage());
    }

    @ExceptionHandler
    ProblemDetail naoEncontrado(CompromissoNaoEncontradoException erro) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", erro.getMessage());
    }

    @ExceptionHandler
    ProblemDetail iaIndisponivel(IaIndisponivelException erro) {
        return problema(HttpStatus.SERVICE_UNAVAILABLE, "IA indisponível", erro.getMessage());
    }

    /** O mesmo erro do comando por texto, com a frase transcrita (spec 005, R18). */
    @ExceptionHandler
    ProblemDetail depoisDeTranscrever(ErroDepoisDeTranscreverException erro) {
        ProblemDetail problema = switch (erro.getCause()) {
            case RegraVioladaException causa -> regraViolada(causa);
            case SituacaoIncompletaException causa -> situacaoIncompleta(causa);
            case IaIndisponivelException causa -> iaIndisponivel(causa);
            default -> throw erro;
        };
        problema.setProperty("frase", erro.frase());
        return problema;
    }

    /** O servidor recusa antes de ler tudo, então a regra do tamanho não chega ao caso de uso. */
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException erro, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String mensagem = "O áudio deve ter até 10 MB";
        ProblemDetail problema = problema(HttpStatus.CONTENT_TOO_LARGE, "Dado recusado", mensagem);
        problema.setProperty("erros", List.of(new ErroDeCampo("audio", mensagem)));
        return handleExceptionInternal(erro, problema, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException erro, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Pedido inválido", "Há campos inválidos");
        problema.setProperty("erros", erro.getFieldErrors().stream()
                .map(campo -> new ErroDeCampo(campo.getField(), campo.getDefaultMessage()))
                .toList());
        return handleExceptionInternal(erro, problema, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException erro, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Pedido inválido",
                "Não foi possível ler o JSON. Confira os valores e os meses, no formato 2027-04");
        return handleExceptionInternal(erro, problema, headers, status, request);
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
