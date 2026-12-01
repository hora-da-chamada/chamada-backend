package br.edu.ufam.chamada_api.exceptions;

import org.springframework.http.HttpStatus;

public class LimiteTentativasException extends ApiException {

    public LimiteTentativasException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}