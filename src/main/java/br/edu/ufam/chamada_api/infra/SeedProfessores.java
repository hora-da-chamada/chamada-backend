package br.edu.ufam.chamada_api.infra;

import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SeedProfessores implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedProfessores.class);

    private final SeedProperties properties;
    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;

    public SeedProfessores(SeedProperties properties,
                           UsuarioRepository repository,
                           PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        List<SeedProperties.ProfessorSeed> lista =
                properties.professores() == null ? List.of() : properties.professores();

        for (SeedProperties.ProfessorSeed p : lista) {
            if (vazio(p.nome()) || vazio(p.email()) || vazio(p.matricula()) || vazio(p.senha())
                    || p.senha().length() < 8 || p.senha().length() > 72) {
                log.warn("Seed de professor ignorado: nome, e-mail, matrícula e senha (8 a 72 caracteres) são obrigatórios");
                continue;
            }

            String email = p.email().trim().toLowerCase();
            String matricula = p.matricula().trim();

            if (repository.findByEmail(email).isPresent()
                    || repository.findByMatricula(matricula).isPresent()) {
                log.info("Seed de professor ignorado, já existe usuário com este e-mail ou matrícula: {}", email);
                continue;
            }

            Usuario professor = new Usuario();
            professor.setNome(p.nome().trim());
            professor.setEmail(email);
            professor.setMatricula(matricula);
            professor.setSenhaHash(passwordEncoder.encode(p.senha()));
            professor.setTipo(TipoUsuario.PROFESSOR);
            repository.save(professor);
            log.info("Professor criado pelo seed: {}", email);
        }
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }
}