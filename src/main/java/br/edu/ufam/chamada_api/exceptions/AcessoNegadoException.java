package br.edu.ufam.chamada_api.exceptions;

import org.springframework.http.HttpStatus;

public class AcessoNegadoException extends ApiException {

    public AcessoNegadoException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}