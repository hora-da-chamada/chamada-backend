package br.edu.ufam.chamada_api.exceptions;

import org.springframework.http.HttpStatus;

public class ConflitoException extends ApiException {

    public ConflitoException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}