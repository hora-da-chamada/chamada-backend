package br.edu.ufam.chamada_api.service;

import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.dto.UsuarioRegistroDTO;
import br.edu.ufam.chamada_api.dto.UsuarioResponseDTO;
import br.edu.ufam.chamada_api.exceptions.ConflitoException;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class UsuarioService {
private final UsuarioRepository repository;
private final PasswordEncoder passwordEncoder;
    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder) {
    this.repository = repository;
    this.passwordEncoder = passwordEncoder;
}

   @Transactional
public UsuarioResponseDTO cadastrar(UsuarioRegistroDTO dto) {
    return criar(dto, TipoUsuario.ALUNO);
}

@Transactional
public UsuarioResponseDTO cadastrarProfessor(UsuarioRegistroDTO dto) {
    return criar(dto, TipoUsuario.PROFESSOR);
}

private UsuarioResponseDTO criar(UsuarioRegistroDTO dto, TipoUsuario tipo) {
    String email = dto.email().trim().toLowerCase();
    String matricula = dto.matricula().trim();

    if (repository.findByMatricula(matricula).isPresent()) {
        throw new ConflitoException("Já existe um usuário com esta matrícula");
    }
    if (repository.findByEmail(email).isPresent()) {
        throw new ConflitoException("Já existe um usuário com este e-mail");
    }

    Usuario usuario = new Usuario();
    usuario.setNome(dto.nome().trim());
    usuario.setEmail(email);
    usuario.setMatricula(matricula);
    usuario.setSenhaHash(passwordEncoder.encode(dto.senha()));
    usuario.setTipo(tipo);

    return UsuarioResponseDTO.fromEntity(repository.save(usuario));
}

    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> listarTodos() {
        return repository.findAll()
                .stream()
                .map(UsuarioResponseDTO::fromEntity)
                .toList();
    }
}