package br.edu.ufam.chamada_api.controller;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import br.edu.ufam.chamada_api.dto.PresencaResponseDTO;
import br.edu.ufam.chamada_api.service.PresencaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.constraints.Pattern;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/presencas")
public class PresencaController {

    private final PresencaService service;

    public PresencaController(PresencaService service) {
        this.service = service;
    }

    public record RegistrarPresencaRequest(@NotNull(message = "O ID da sessão é obrigatório") UUID sessaoId,

        @NotBlank(message = "O código de acesso é obrigatório")
        @Pattern(regexp = "\\d{4}", message = "O código de acesso deve ter 4 dígitos")
        String codigoAcesso) {}

@PostMapping
public ResponseEntity<PresencaResponseDTO> registrar(
        @RequestBody @Valid RegistrarPresencaRequest request, Principal principal) {
    UUID alunoId = UUID.fromString(principal.getName());
    return ResponseEntity.ok(
            service.registrarPresenca(request.sessaoId(), alunoId, request.codigoAcesso()));
}
}