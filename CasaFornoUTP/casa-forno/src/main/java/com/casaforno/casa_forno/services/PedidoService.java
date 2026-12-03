package com.casaforno.casa_forno.services;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.casaforno.casa_forno.dto.PagoPedidoRequest;
import com.casaforno.casa_forno.models.DetallePedido;
import com.casaforno.casa_forno.models.EstadoPedido;
import com.casaforno.casa_forno.models.Pedido;
import com.casaforno.casa_forno.models.Producto;
import com.casaforno.casa_forno.models.Usuario;
import com.casaforno.casa_forno.repositories.PedidoRepository;
import com.casaforno.casa_forno.repositories.ProductoRepository;

/**
 * Cobra con Culqi y registra el pedido.
 * Orden: 1) el servidor calcula el total con los precios de la base de datos, 2) cobra,
 * 3) guarda pedido + detalle. Si guardar falla, devuelve el dinero.
 */
@Service
public class PedidoService {

    private final PedidoRepository pedidos;
    private final ProductoRepository productos;
    private final PasarelaPagoService pasarela;

    public PedidoService(PedidoRepository pedidos, ProductoRepository productos, PasarelaPagoService pasarela) {
        this.pedidos = pedidos;
        this.productos = productos;
        this.pasarela = pasarela;
    }

    /** usuario = null cuando compra un visitante sin sesión. */
    public Pedido pagar(PagoPedidoRequest datos, Usuario usuario) {
        if (!pasarela.estaConfigurada()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La pasarela de pagos no está configurada.");
        }

        String nombre;
        String correo;
        String telefono;
        if (usuario != null) {
            nombre = usuario.getNombre();
            correo = usuario.getCorreo();
            telefono = vacioANulo(datos.telefono());
        } else {
            nombre = vacioANulo(datos.nombre());
            correo = vacioANulo(datos.correo());
            telefono = vacioANulo(datos.telefono());
            if (nombre == null || nombre.length() < 2) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa tu nombre (mínimo 2 caracteres)");
            }
            if (correo == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa tu correo para enviarte el comprobante");
            }
            if (telefono == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa tu celular de contacto");
            }
        }

        // Une productos repetidos y valida cada uno contra la base de datos
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (PagoPedidoRequest.Item item : datos.items()) {
            cantidades.merge(item.idProducto(), item.cantidad(), Integer::sum);
        }
        List<Producto> encontrados = productos.findAllById(cantidades.keySet());
        Pedido pedido = new Pedido();
        BigDecimal total = BigDecimal.ZERO;
        for (Producto p : encontrados) {
            int cantidad = cantidades.get(p.getId());
            if (!p.isVisible() || (p.getCategoria() != null && !p.getCategoria().isVisible())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "\"" + p.getNombre() + "\" ya no está disponible. Quítalo del carrito.");
            }
            if (cantidad > 20) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Máximo 20 unidades por producto");
            }
            DetallePedido d = new DetallePedido();
            d.setPedido(pedido);
            d.setProducto(p);
            d.setNombreProducto(p.getNombre());
            d.setPrecioUnitario(p.getPrecio());
            d.setCantidad(cantidad);
            d.setSubtotal(p.getPrecio().multiply(BigDecimal.valueOf(cantidad)));
            pedido.getDetalles().add(d);
            total = total.add(d.getSubtotal());
        }
        if (encontrados.size() != cantidades.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un producto del carrito ya no existe. Actualiza tu carrito.");
        }

        pedido.setUsuario(usuario);
        pedido.setNombreCliente(nombre);
        pedido.setCorreoCliente(correo);
        pedido.setTelefonoCliente(telefono);
        pedido.setTotal(total);
        pedido.setMetodoPago(datos.metodo());

        PasarelaPagoService.ResultadoPago pago;
        try {
            pago = pasarela.cobrar(total, datos.token(), correo, "Casa Forno - pedido en línea");
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, ex.getMessage());
        }
        if (!pago.aprobado()) {
            // Se guarda también el intento rechazado, para tener el registro completo de pedidos
            pedido.setEstadoPago(pago.estado());
            pedido.setCulqiCargoId(pago.id() == null || pago.id().isEmpty() ? null : pago.id());
            pedido.setEstado(EstadoPedido.RECHAZADO);
            try {
                pedidos.save(pedido);
            } catch (RuntimeException ignorado) {
                // el rechazo se informa igual aunque no se pueda guardar el intento
            }
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, PasarelaPagoService.mensajeDeRechazo(pago));
        }

        pedido.setEstadoPago(pago.estado());
        pedido.setCulqiCargoId(pago.id());
        try {
            return pedidos.save(pedido);
        } catch (RuntimeException ex) {
            pasarela.reembolsar(pago.id(), total);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo registrar el pedido. Tu pago fue devuelto.");
        }
    }

    private static String vacioANulo(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
