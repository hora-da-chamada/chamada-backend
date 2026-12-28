package br.edu.ufam.chamada_api.controller;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import br.edu.ufam.chamada_api.dto.PresencaResponseDTO;
import br.edu.ufam.chamada_api.dto.SessaoAbertaResponseDTO;
import br.edu.ufam.chamada_api.dto.SessaoChamadaResponseDTO;
import br.edu.ufam.chamada_api.service.SessaoChamadaService;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/sessoes")
public class SessaoChamadaController {

    private final SessaoChamadaService service;

    public SessaoChamadaController(SessaoChamadaService service) {
        this.service = service;
    }

    public record AbrirSessaoRequest(@NotBlank(message = "O nome da disciplina é obrigatório") String nomeDisciplina) {}

    @PostMapping
public ResponseEntity<SessaoAbertaResponseDTO> abrirSessao(
        @RequestBody @Valid AbrirSessaoRequest request, Principal principal) {
    UUID professorId = UUID.fromString(principal.getName());
    return ResponseEntity.ok(service.abrirSessao(professorId, request.nomeDisciplina()));
}

@GetMapping("/minhas")
public ResponseEntity<Page<SessaoAbertaResponseDTO>> minhas(
        Principal principal,
        @PageableDefault(size = 20, sort = "dataHoraInicio", direction = Sort.Direction.DESC) Pageable pageable) {
    UUID professorId = UUID.fromString(principal.getName());
    return ResponseEntity.ok(service.listarSessoesDoProfessor(professorId, pageable));
}


    @PutMapping("/{id}/encerrar")
public ResponseEntity<SessaoChamadaResponseDTO> encerrar(@PathVariable UUID id, Principal principal) {
    UUID professorId = UUID.fromString(principal.getName());
    return ResponseEntity.ok(service.encerrarSessao(id, professorId));
}

@GetMapping("/{id}/presencas")
public ResponseEntity<Page<PresencaResponseDTO>> listarPresencas(
        @PathVariable UUID id,
        Principal principal,
        @PageableDefault(size = 50, sort = "dataHoraRegistro") Pageable pageable) {
    UUID professorId = UUID.fromString(principal.getName());
    return ResponseEntity.ok(service.listarPresencas(id, professorId, pageable));
}
@GetMapping("/ativas")
public ResponseEntity<Page<SessaoChamadaResponseDTO>> listarAtivas(
        @PageableDefault(size = 20, sort = "dataHoraInicio", direction = Sort.Direction.DESC) Pageable pageable) {
    return ResponseEntity.ok(service.listarSessoesAtivas(pageable));
}

@GetMapping("/historico")
public ResponseEntity<Page<SessaoChamadaResponseDTO>> historico(
        Principal principal,
        @PageableDefault(size = 20, sort = "dataHoraInicio", direction = Sort.Direction.DESC) Pageable pageable) {
    UUID professorId = UUID.fromString(principal.getName());
    return ResponseEntity.ok(service.listarHistorico(professorId, pageable));
}
}