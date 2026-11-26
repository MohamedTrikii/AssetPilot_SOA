package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.exception.BusinessRuleException;
import com.assetpilot.asset_service.exception.EquipmentPreconditionException;
import com.assetpilot.asset_service.exception.RemoteServiceException;
import com.assetpilot.asset_service.exception.ResourceNotFoundException;
import jakarta.persistence.OptimisticLockException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Gestion centralisée des erreurs au format Problem Details (RFC 7807).
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Ressource introuvable", e.getMessage());
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail handleBusiness(BusinessRuleException e) {
        return problem(HttpStatus.CONFLICT, "Règle métier non respectée", e.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleIntegrity(DataIntegrityViolationException e) {
        return problem(HttpStatus.CONFLICT, "Contrainte d'intégrité violée", "La donnée existe déjà ou est référencée");
    }

    @ExceptionHandler(EquipmentPreconditionException.class)
    public ResponseEntity<ProblemDetail> handleEquipmentPrecondition(EquipmentPreconditionException e) {
        HttpStatus status = switch (e.getReason()) {
            case REQUIRED -> HttpStatus.PRECONDITION_REQUIRED;
            case INVALID -> HttpStatus.BAD_REQUEST;
            case FAILED -> HttpStatus.PRECONDITION_FAILED;
        };
        String title = switch (e.getReason()) {
            case REQUIRED -> "Précondition requise";
            case INVALID -> "If-Match invalide";
            case FAILED -> "Précondition non satisfaite";
        };
        return ResponseEntity.status(status).body(problem(status, title, e.getMessage()));
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
    public ProblemDetail handleOptimisticLock(RuntimeException e) {
        return optimisticConflict();
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return problem(HttpStatus.BAD_REQUEST, "Paramètre invalide",
                "Valeur invalide pour '" + e.getName() + "' : " + e.getValue());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraint(ConstraintViolationException e) {
        return problem(HttpStatus.BAD_REQUEST, "Données invalides", e.getMessage());
    }

    @ExceptionHandler(RemoteServiceException.class)
    public ProblemDetail handleRemote(RemoteServiceException e) {
        log.warn("Erreur du service distant {} [{}] : {}", e.getService(), e.getRemoteCode(), e.getMessage());
        ProblemDetail problem = problem(e.getStatus(), "Erreur du service " + e.getService(), e.getMessage());
        problem.setProperty("service", e.getService());
        problem.setProperty("remoteCode", e.getRemoteCode());
        return problem;
    }

    /** Circuit breaker ouvert : le service distant n'est pas appelé, réponse immédiate 503. */
    @ExceptionHandler(CallNotPermittedException.class)
    public ProblemDetail handleCircuitOpen(CallNotPermittedException e) {
        String circuit = e.getCausingCircuitBreakerName();
        log.warn("Appel refusé : circuit breaker '{}' ouvert", circuit);
        ProblemDetail problem = problem(HttpStatus.SERVICE_UNAVAILABLE, "Service temporairement indisponible",
                "Le service distant est en panne : appels suspendus par le circuit breaker '" + circuit + "'");
        problem.setProperty("service", circuit + "-service");
        problem.setProperty("remoteCode", "CIRCUIT_OPEN");
        return problem;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Données invalides",
                "La requête contient " + errors.size() + " champ(s) invalide(s)");
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(problem(HttpStatus.BAD_REQUEST, "Corps de requête illisible",
                "JSON invalide ou valeur d'énumération inconnue"));
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception e) {
        if (hasOptimisticLockCause(e)) {
            return optimisticConflict();
        }
        log.error("Erreur inattendue", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne", "Une erreur inattendue est survenue");
    }

    private ProblemDetail optimisticConflict() {
        return problem(HttpStatus.CONFLICT, "Conflit de concurrence",
                "L'équipement a été modifié par une autre opération");
    }

    private static boolean hasOptimisticLockCause(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof OptimisticLockingFailureException || cause instanceof OptimisticLockException) {
                return true;
            }
        }
        return false;
    }

    private static ProblemDetail problem(HttpStatusCode status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }
}
