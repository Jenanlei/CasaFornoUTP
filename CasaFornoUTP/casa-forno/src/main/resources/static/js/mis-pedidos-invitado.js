/* Pedidos de quien compró SIN sesión. El navegador recuerda { id, correo } de sus compras (localStorage)
   y el servidor entrega el pedido solo si número y correo coinciden. */
(function () {
  const CLAVE = 'cf_pedidos_invitado';
  const ESTADOS = { PAGADO: 'Pagado', EN_PREPARACION: 'En preparación', ENTREGADO: 'Entregado', CANCELADO: 'Cancelado', RECHAZADO: 'Pago rechazado' };
  const esc = t => String(t).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  function recordados() {
    try { const l = JSON.parse(localStorage.getItem(CLAVE) || '[]'); return Array.isArray(l) ? l : []; }
    catch (e) { return []; }
  }
  function recordar(id, correo) {
    const lista = recordados().filter(x => x.id !== id);
    lista.unshift({ id: id, correo: correo });
    try { localStorage.setItem(CLAVE, JSON.stringify(lista.slice(0, 20))); } catch (e) { /* sin almacenamiento */ }
  }

  function tarjeta(p) {
    const malo = p.estado === 'RECHAZADO' || p.estado === 'CANCELADO';
    return `
      <div class="card mb-3">
        <div class="card-header d-flex flex-wrap justify-content-between gap-2">
          <strong>Pedido #${p.id}</strong>
          <span>${new Date(p.fecha).toLocaleString('es-PE')}</span>
          <span class="badge ${malo ? 'text-bg-danger' : 'text-bg-success'}">${esc(ESTADOS[p.estado] || p.estado)}</span>
        </div>
        <div class="table-responsive">
          <table class="table table-sm mb-0">
            <thead><tr><th>Producto</th><th class="text-end">Precio</th><th class="text-end">Cant.</th><th class="text-end">Subtotal</th></tr></thead>
            <tbody>${p.lineas.map(l => `
              <tr><td>${esc(l.producto)}</td><td class="text-end">S/ ${Number(l.precioUnitario).toFixed(2)}</td>
              <td class="text-end">${l.cantidad}</td><td class="text-end">S/ ${Number(l.subtotal).toFixed(2)}</td></tr>`).join('')}
            </tbody>
          </table>
        </div>
        <div class="card-footer d-flex justify-content-between">
          <span class="text-muted">Pago: ${p.metodoPago === 'YAPE' ? 'Yape' : 'Tarjeta'}</span>
          <strong>Total: S/ ${Number(p.total).toFixed(2)}</strong>
        </div>
      </div>`;
  }

  async function consultar(id, correo) {
    return cfApi('/api/pedidos/consultar', { method: 'POST', body: { id: Number(id), correo: correo } });
  }

  async function pintarRecordados() {
    const caja = document.getElementById('pedidosInvitado');
    const lista = recordados();
    if (!caja || !lista.length) return;
    const resultados = await Promise.all(lista.map(x => consultar(x.id, x.correo).catch(() => null)));
    const validos = resultados.filter(Boolean);
    if (validos.length) caja.innerHTML = validos.map(tarjeta).join('');
  }

  document.addEventListener('DOMContentLoaded', function () {
    const form = document.getElementById('formConsulta');
    if (!form) return;
    const alerta = document.getElementById('consultaAlerta');
    pintarRecordados();
    form.addEventListener('submit', async function (ev) {
      ev.preventDefault();
      alerta.classList.add('d-none');
      const id = document.getElementById('consultaId').value.trim();
      const correo = document.getElementById('consultaCorreo').value.trim();
      if (!id || !correo) {
        alerta.textContent = 'Ingresa el número de pedido y tu correo.';
        return alerta.classList.remove('d-none');
      }
      try {
        const pedido = await consultar(id, correo);
        recordar(pedido.id, correo);
        await pintarRecordados();
      } catch (e) {
        alerta.textContent = cfTextoError(e);
        alerta.classList.remove('d-none');
      }
    });
  });
})();
