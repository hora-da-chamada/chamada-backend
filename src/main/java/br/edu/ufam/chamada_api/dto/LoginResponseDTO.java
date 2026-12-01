package br.edu.ufam.chamada_api.dto;

public record LoginResponseDTO(String token, UsuarioResponseDTO usuario) {}