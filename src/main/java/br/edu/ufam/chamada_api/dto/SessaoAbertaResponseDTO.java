package br.edu.ufam.chamada_api.dto;

import br.edu.ufam.chamada_api.domain.SessaoChamada;

import java.time.LocalDateTime;
import java.util.UUID;

public record SessaoAbertaResponseDTO(
    UUID id,
    String nomeDisciplina,
    LocalDateTime dataHoraInicio,
    boolean ativa,
    String codigoAcesso
) {
    public static SessaoAbertaResponseDTO fromEntity(SessaoChamada sessao) {
        return new SessaoAbertaResponseDTO(
            sessao.getId(),
            sessao.getNomeDisciplina(),
            sessao.getDataHoraInicio(),
            sessao.isAtiva(),
            sessao.getCodigoAcesso()
        );
    }
}