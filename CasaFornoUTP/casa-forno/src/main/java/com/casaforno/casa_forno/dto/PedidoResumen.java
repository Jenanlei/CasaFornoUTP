package com.casaforno.casa_forno.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.casaforno.casa_forno.models.Pedido;

/** Pedido tal como se muestra al cliente (sin exponer entidades JPA). */
public record PedidoResumen(Long id, LocalDateTime fecha, BigDecimal total, String metodoPago,
        String estado, List<Linea> lineas) {

    public record Linea(String producto, BigDecimal precioUnitario, Integer cantidad, BigDecimal subtotal) {
    }

    public static PedidoResumen de(Pedido p) {
        return new PedidoResumen(p.getId(), p.getFecha(), p.getTotal(), p.getMetodoPago(),
                p.getEstado().name(),
                p.getDetalles().stream()
                        .map(d -> new Linea(d.getNombreProducto(), d.getPrecioUnitario(), d.getCantidad(), d.getSubtotal()))
                        .toList());
    }
}
