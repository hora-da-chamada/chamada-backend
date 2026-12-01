package br.edu.ufam.chamada_api.exceptions;

import org.springframework.http.HttpStatus;

public class RegraDeNegocioException extends ApiException {

    public RegraDeNegocioException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }
}