package br.edu.ufam.chamada_api.exceptions;

import org.springframework.http.HttpStatus;

public class NaoAutenticadoException extends ApiException {

    public NaoAutenticadoException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}