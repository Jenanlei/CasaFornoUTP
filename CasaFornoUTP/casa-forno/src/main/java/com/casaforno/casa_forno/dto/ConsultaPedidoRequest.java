package com.casaforno.casa_forno.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Para que quien compró SIN sesión consulte su pedido: número de pedido + correo con el que compró. */
public record ConsultaPedidoRequest(
        @NotNull(message = "Ingresa el número de pedido")
        @Positive(message = "El número de pedido no es válido")
        Long id,

        @NotBlank(message = "Ingresa el correo con el que compraste")
        @Email(message = "Ingresa un correo válido")
        String correo) {
}
