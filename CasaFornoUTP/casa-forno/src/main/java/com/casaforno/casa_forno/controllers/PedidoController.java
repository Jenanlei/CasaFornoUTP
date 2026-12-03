package com.casaforno.casa_forno.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.casaforno.casa_forno.config.RutasPorRol;
import com.casaforno.casa_forno.dto.ConsultaPedidoRequest;
import com.casaforno.casa_forno.dto.PagoPedidoRequest;
import com.casaforno.casa_forno.dto.PedidoResumen;
import com.casaforno.casa_forno.models.Reserva;
import com.casaforno.casa_forno.models.Usuario;
import com.casaforno.casa_forno.repositories.PedidoRepository;
import com.casaforno.casa_forno.repositories.ReservaRepository;
import com.casaforno.casa_forno.repositories.UsuarioRepository;
import com.casaforno.casa_forno.services.PasarelaPagoService;
import com.casaforno.casa_forno.services.PedidoService;

import jakarta.validation.Valid;

/** Pagos con Culqi y "Mis pedidos / Mis reservas" del cliente. */
@RestController
public class PedidoController {

    private final PedidoService servicio;
    private final PasarelaPagoService pasarela;
    private final PedidoRepository pedidos;
    private final ReservaRepository reservas;
    private final UsuarioRepository usuarios;

    public PedidoController(PedidoService servicio, PasarelaPagoService pasarela, PedidoRepository pedidos,
            ReservaRepository reservas, UsuarioRepository usuarios) {
        this.servicio = servicio;
        this.pasarela = pasarela;
        this.pedidos = pedidos;
        this.reservas = reservas;
        this.usuarios = usuarios;
    }

    /** Llave PÚBLICA para abrir el Checkout (la secreta nunca sale del servidor). Pública. */
    @GetMapping("/api/pedidos/config")
    public Map<String, Object> config() {
        return Map.of("activa", pasarela.estaConfigurada(), "publicKey", pasarela.getPublicKey());
    }

    /** Con sesión (CLIENTE) se usa su cuenta; sin sesión se piden nombre, correo y celular. */
    @PostMapping("/api/pedidos/pagar")
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoResumen pagar(@Valid @RequestBody PagoPedidoRequest datos, Authentication authentication) {
        Usuario usuario = RutasPorRol.tiene(authentication, "ROLE_CLIENTE") ? usuarioDe(authentication) : null;
        return PedidoResumen.de(servicio.pagar(datos, usuario));
    }

    /** Visitante sin sesión: ve su pedido con número + correo. Mismo mensaje si no coincide (no revela qué falló). */
    @PostMapping("/api/pedidos/consultar")
    public PedidoResumen consultar(@Valid @RequestBody ConsultaPedidoRequest datos) {
        return pedidos.findByIdAndCorreoClienteIgnoreCase(datos.id(), datos.correo().trim())
                .map(PedidoResumen::de)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No encontramos un pedido con esos datos"));
    }

    @GetMapping("/api/mis-pedidos")
    @PreAuthorize("hasRole('CLIENTE')")
    public List<PedidoResumen> misPedidos(Authentication authentication) {
        return pedidos.findByUsuarioOrderByFechaDesc(usuarioDe(authentication)).stream()
                .map(PedidoResumen::de).toList();
    }

    @GetMapping("/api/mis-reservas")
    @PreAuthorize("hasRole('CLIENTE')")
    public List<Map<String, Object>> misReservas(Authentication authentication) {
        List<Reserva> lista = reservas.findByUsuarioOrderByFechaDescHoraDesc(usuarioDe(authentication));
        return lista.stream().<Map<String, Object>>map(r -> Map.of(
                "id", r.getId(),
                "fecha", r.getFecha().toString(),
                "hora", r.getHora().toString(),
                "personas", r.getPersonas(),
                "nota", r.getNota() == null ? "" : r.getNota(),
                "estado", r.getEstado().name())).toList();
    }

    private Usuario usuarioDe(Authentication authentication) {
        return usuarios.findByCorreoIgnoreCase(authentication.getName()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión no corresponde a un usuario válido"));
    }
}
