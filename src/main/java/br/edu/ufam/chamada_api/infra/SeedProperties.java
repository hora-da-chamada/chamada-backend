package br.edu.ufam.chamada_api.infra;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.seed")
public record SeedProperties(List<ProfessorSeed> professores) {

    public record ProfessorSeed(String nome, String email, String matricula, String senha) {}
}