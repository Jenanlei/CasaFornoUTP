const CF_ESTADOS_PEDIDO = { PAGADO: 'Pagado', EN_PREPARACION: 'En preparación', ENTREGADO: 'Entregado', CANCELADO: 'Cancelado', RECHAZADO: 'Pago rechazado' };
const CF_ESTADOS_RESERVA = { PENDIENTE: 'Pendiente', CONFIRMADA: 'Confirmada', CANCELADA: 'Cancelada' };

function cfEscapar(t) {
  return String(t).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

document.addEventListener('DOMContentLoaded', async function () {
  const cajaPedidos = document.getElementById('misPedidos');
  const cajaReservas = document.getElementById('misReservas');
  if (!cajaPedidos || !cajaReservas) return;

  try {
    const pedidos = await cfApi('/api/mis-pedidos');
    cajaPedidos.innerHTML = pedidos.length ? pedidos.map(p => `
      <div class="card mb-3">
        <div class="card-header d-flex flex-wrap justify-content-between gap-2">
          <strong>Pedido #${p.id}</strong>
          <span>${new Date(p.fecha).toLocaleString('es-PE')}</span>
          <span class="badge ${p.estado === 'RECHAZADO' || p.estado === 'CANCELADO' ? 'text-bg-danger' : 'text-bg-success'}">${cfEscapar(CF_ESTADOS_PEDIDO[p.estado] || p.estado)}</span>
        </div>
        <div class="table-responsive">
          <table class="table table-sm mb-0">
            <thead><tr><th>Producto</th><th class="text-end">Precio</th><th class="text-end">Cant.</th><th class="text-end">Subtotal</th></tr></thead>
            <tbody>${p.lineas.map(l => `
              <tr><td>${cfEscapar(l.producto)}</td><td class="text-end">S/ ${Number(l.precioUnitario).toFixed(2)}</td>
              <td class="text-end">${l.cantidad}</td><td class="text-end">S/ ${Number(l.subtotal).toFixed(2)}</td></tr>`).join('')}
            </tbody>
          </table>
        </div>
        <div class="card-footer d-flex justify-content-between">
          <span class="text-muted">Pago: ${cfEscapar(p.metodoPago === 'YAPE' ? 'Yape' : 'Tarjeta')}</span>
          <strong>Total: S/ ${Number(p.total).toFixed(2)}</strong>
        </div>
      </div>`).join('') : '<p class="text-muted">Aún no tienes pedidos. Explora la carta y haz tu primer pedido.</p>';
  } catch (e) {
    cajaPedidos.innerHTML = '<p class="text-muted">No se pudieron cargar tus pedidos.</p>';
  }

  try {
    const reservas = await cfApi('/api/mis-reservas');
    cajaReservas.innerHTML = reservas.length ? `
      <div class="table-responsive"><table class="table align-middle">
        <thead><tr><th>Fecha</th><th>Hora</th><th>Personas</th><th>Nota</th><th>Estado</th></tr></thead>
        <tbody>${reservas.map(r => `
          <tr><td>${cfEscapar(r.fecha)}</td><td>${cfEscapar(r.hora.slice(0, 5))}</td><td>${r.personas}</td>
          <td>${cfEscapar(r.nota)}</td><td><span class="badge text-bg-secondary">${cfEscapar(CF_ESTADOS_RESERVA[r.estado] || r.estado)}</span></td></tr>`).join('')}
        </tbody></table></div>` : '<p class="text-muted">Aún no tienes reservas.</p>';
  } catch (e) {
    cajaReservas.innerHTML = '<p class="text-muted">No se pudieron cargar tus reservas.</p>';
  }
});
