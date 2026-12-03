package com.casaforno.casa_forno.controllers;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.casaforno.casa_forno.config.RutasPorRol;

/** Páginas de pedidos: la del cliente con sesión y la pública (visitante que compró sin cuenta). */
@Controller
public class PedidosPaginaController {

    /** Zona de cliente (SecurityConfig exige rol CLIENTE en /cliente/**). */
    @GetMapping("/cliente/mis-pedidos")
    public String misPedidos(Model model) {
        model.addAttribute("clienteView", true);
        model.addAttribute("inicioUrl", "/cliente/index");
        return "mis-pedidos";
    }

    /** Sin sesión: consulta por número de pedido + correo. Con sesión va a su propia página. */
    @GetMapping("/mis-pedidos")
    public String misPedidosInvitado(Authentication authentication) {
        if (RutasPorRol.tiene(authentication, "ROLE_CLIENTE")) {
            return "redirect:/cliente/mis-pedidos";
        }
        if (RutasPorRol.haySesion(authentication)) {
            return "redirect:" + RutasPorRol.inicio(authentication);
        }
        return "mis-pedidos-invitado";
    }
}
