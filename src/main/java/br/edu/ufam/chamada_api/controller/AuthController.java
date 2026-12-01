package br.edu.ufam.chamada_api.controller;

import br.edu.ufam.chamada_api.dto.LoginRequestDTO;
import br.edu.ufam.chamada_api.dto.LoginResponseDTO;
import br.edu.ufam.chamada_api.dto.UsuarioResponseDTO;
import br.edu.ufam.chamada_api.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(@RequestBody @Valid LoginRequestDTO dto) {
        return ResponseEntity.ok(service.login(dto));
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioResponseDTO> me(Principal principal) {
        return ResponseEntity.ok(service.buscarPorId(UUID.fromString(principal.getName())));
    }
}