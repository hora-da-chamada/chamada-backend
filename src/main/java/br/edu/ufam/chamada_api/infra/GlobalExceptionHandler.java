package br.edu.ufam.chamada_api.infra;
import br.edu.ufam.chamada_api.exceptions.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ErroPadrao(LocalDateTime timestamp, String erro, int status) {}

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErroPadrao> tratarApi(ApiException ex) {
        return resposta(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErroPadrao> tratarIntegridade(DataIntegrityViolationException ex) {
        log.warn("Violação de integridade", ex);
        return resposta(HttpStatus.CONFLICT, "Registro duplicado ou dados inconsistentes.");
    }

    // rede de segurança: o detalhe vai pro log, nunca pro cliente
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroPadrao> tratarInesperado(Exception ex) {
        log.error("Erro inesperado", ex);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno do servidor");
    }

    // validação (@Valid): mesmo formato que você já tinha
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String mensagens = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return ResponseEntity.status(status)
                .body(new ErroPadrao(LocalDateTime.now(), "Erro de validação: " + mensagens, status.value()));
    }

    // erros do próprio Spring MVC (rota inexistente, JSON malformado, UUID inválido...)
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        String mensagem = (body instanceof ProblemDetail pd && pd.getDetail() != null)
                ? pd.getDetail() : "Requisição inválida";
        return ResponseEntity.status(statusCode).headers(headers)
                .body(new ErroPadrao(LocalDateTime.now(), mensagem, statusCode.value()));
    }

    private ResponseEntity<ErroPadrao> resposta(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status)
                .body(new ErroPadrao(LocalDateTime.now(), mensagem, status.value()));
    }
}