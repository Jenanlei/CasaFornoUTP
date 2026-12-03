package com.casaforno.casa_forno.models;

/** Estado del pedido. Un pedido nace PAGADO: solo se registra cuando Culqi aprobó el cobro. */
public enum EstadoPedido {
    PAGADO,
    EN_PREPARACION,
    ENTREGADO,
    CANCELADO,
    /** Intento de pago que Culqi rechazó: se guarda para tener el registro completo. */
    RECHAZADO
}
