package com.casaforno.casa_forno.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.casaforno.casa_forno.models.Rol;
import com.casaforno.casa_forno.models.Usuario;
import com.casaforno.casa_forno.repositories.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api")
public class UsuarioController {

    private final UsuarioRepository repo;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public UsuarioController(
            UsuarioRepository repo,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository) {
        this.repo = repo;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    public record LoginRequest(
            @NotBlank(message = "El correo es obligatorio") String correo,
            @NotBlank(message = "La contraseña es obligatoria") String clave,
            @NotNull(message = "Indica el tipo de cuenta") Rol rol) {}

    public record LoginResponse(Long id, String nombre, String correo, Rol rol) {}

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("permitAll()")
    public Usuario registrar(@Valid @RequestBody Usuario datos) {
        String correo = datos.getCorreo().trim().toLowerCase();
        boolean existe = repo.findByCorreoIgnoreCase(correo).isPresent();
        if (existe) throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta registrada con ese correo.");
        datos.setId(null);
        datos.setCorreo(correo);
        datos.setRol(Rol.CLIENTE);   // nadie se registra como ADMIN desde la API
        return repo.save(datos);
    }

    @PostMapping("/auth/login")
    @PreAuthorize("permitAll()")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest req,
            HttpServletRequest request,
            HttpServletResponse response) {
        String correo = req.correo().trim().toLowerCase();
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(correo, req.clave()));
        } catch (AuthenticationException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos");
        }

        Usuario usuario = repo.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos"));
        if (usuario.getRol() != req.rol()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos");
        }

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return ResponseEntity.ok(new LoginResponse(
                usuario.getId(), usuario.getNombre(), usuario.getCorreo(), usuario.getRol()));
    }

}