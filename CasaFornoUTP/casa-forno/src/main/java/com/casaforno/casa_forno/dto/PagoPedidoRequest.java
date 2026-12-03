package com.casaforno.casa_forno.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Lo que envía el navegador al pagar. NO trae precios ni total: el servidor los toma de la base de datos.
 * nombre / correo / telefono solo se usan cuando no hay sesión.
 */
public record PagoPedidoRequest(
        @NotEmpty(message = "El carrito está vacío")
        @Size(max = 30, message = "Demasiados productos en el carrito")
        List<@Valid Item> items,

        @NotBlank(message = "No se recibió el token de pago")
        @Pattern(regexp = "[A-Za-z0-9_]{5,64}", message = "El token de pago no es válido")
        String token,

        @NotNull(message = "Elige el medio de pago")
        @Pattern(regexp = "TARJETA|YAPE", message = "Medio de pago no válido")
        String metodo,

        @Size(max = 100, message = "El nombre no puede superar 100 caracteres")
        String nombre,

        @Email(message = "Ingresa un correo válido")
        @Size(max = 100, message = "El correo no puede superar 100 caracteres")
        String correo,

        @Pattern(regexp = "^$|^9\\d{8}$", message = "Ingresa un celular de 9 dígitos que empiece con 9")
        String telefono) {

    public record Item(
            @NotNull(message = "Falta el producto")
            Long idProducto,

            @NotNull(message = "Indica la cantidad")
            @Min(value = 1, message = "Mínimo 1 unidad por producto")
            @Max(value = 20, message = "Máximo 20 unidades por producto")
            Integer cantidad) {
    }
}
