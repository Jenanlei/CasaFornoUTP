/* ============================================================
   Carrito de compras + datos + pago con Culqi (Checkout v4, modo pruebas)
   Pasos: 1) carrito  2) datos del cliente  3) medio de pago (tarjeta / Yape) -> "Casa Forno Pago"
   - El carrito vive en localStorage (solo para mostrar). El servidor NO confía en estos precios:
     recibe solo { idProducto, cantidad } y calcula el total con la base de datos.
   - Eventos con delegación y registrados una sola vez (compatible con la navegación sin recargar).
   ============================================================ */
(function () {
  const CLAVE = 'cf_carrito';
  let procesando = false;
  let paso = 1;
  let configCulqi = null;
  let metodoActual = 'TARJETA';

  const $ = id => document.getElementById(id);
  const dinero = n => 'S/ ' + Number(n).toFixed(2);
  const esc = t => String(t).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const hayCliente = () => document.body.dataset.clienteView === 'true';

  function leer() {
    try {
      const lista = JSON.parse(localStorage.getItem(CLAVE) || '[]');
      return Array.isArray(lista) ? lista.filter(l => l && l.id && l.cantidad > 0) : [];
    } catch (e) { return []; }
  }
  function guardar(lista) {
    try { localStorage.setItem(CLAVE, JSON.stringify(lista)); } catch (e) { /* sin almacenamiento */ }
    pintar();
  }
  const total = lista => lista.reduce((s, l) => s + l.precio * l.cantidad, 0);
  const cantidadTotal = lista => lista.reduce((s, l) => s + l.cantidad, 0);

  function agregar(id, nombre, precio) {
    const lista = leer();
    const linea = lista.find(l => String(l.id) === String(id));
    if (linea) { linea.cantidad = Math.min(20, linea.cantidad + 1); }
    else { lista.push({ id: Number(id), nombre, precio: Number(precio), cantidad: 1 }); }
    guardar(lista);
  }

  function alerta(msg) {
    const a = $('carritoAlerta');
    if (!a) return;
    a.textContent = msg || '';
    a.classList.toggle('d-none', !msg);
  }

  /* ---------------------------- pintar ---------------------------- */
  function pintar() {
    const lista = leer();
    const badge = $('carritoBadge');
    if (badge) {
      const c = cantidadTotal(lista);
      badge.textContent = c;
      badge.classList.toggle('d-none', c === 0);
    }
    const ul = $('carritoLista');
    if (!ul) return;
    $('carritoVacio').classList.toggle('d-none', lista.length > 0 || paso !== 1);
    $('carritoResumen1').classList.toggle('d-none', lista.length === 0);
    $('carritoTotal').textContent = dinero(total(lista));
    ul.innerHTML = lista.map(l => `
      <li class="list-group-item bg-transparent d-flex align-items-center gap-3 px-0 py-3">
        <div class="me-auto">
          <div class="fw-semibold">${esc(l.nombre)}</div>
          <small class="text-muted">${dinero(l.precio)} c/u</small>
        </div>
        <div class="btn-group btn-group-sm" role="group" aria-label="Cantidad">
          <button type="button" class="btn btn-outline-secondary" data-carrito-menos="${l.id}" aria-label="Quitar uno"><i class="bi bi-dash"></i></button>
          <span class="btn btn-outline-secondary disabled text-body">${l.cantidad}</span>
          <button type="button" class="btn btn-outline-secondary" data-carrito-mas="${l.id}" aria-label="Agregar uno"><i class="bi bi-plus"></i></button>
        </div>
        <strong class="text-end" style="min-width:5rem">${dinero(l.precio * l.cantidad)}</strong>
      </li>`).join('');
    pintarPie();
  }

  function pintarPie() {
    const lista = leer();
    const sig = $('carritoSiguiente');
    if (!sig) return;
    const enExito = !$('carritoExito').classList.contains('d-none');
    $('carritoPie').classList.toggle('d-none', enExito);
    $('carritoAtras').classList.toggle('d-none', paso === 1);
    sig.disabled = procesando || (paso === 1 && lista.length === 0);
    sig.innerHTML = paso === 1 ? 'Continuar <i class="bi bi-arrow-right ms-1"></i>'
      : paso === 2 ? 'Continuar al pago <i class="bi bi-arrow-right ms-1"></i>'
      : `<i class="bi bi-lock-fill me-1"></i>Pagar ${dinero(total(lista))}`;
    document.querySelectorAll('#carritoPasos .carrito-paso').forEach(li => {
      const n = Number(li.dataset.paso);
      li.classList.toggle('active', n === paso);
      li.classList.toggle('done', n < paso);
    });
  }

  function irAPaso(n) {
    paso = n;
    alerta('');
    ['cfPaso1', 'cfPaso2', 'cfPaso3'].forEach((id, i) => $(id).classList.toggle('d-none', i + 1 !== n));
    if (n === 2) prepararDatos();
    if (n === 3) prepararResumen();
    pintar();
  }

  /* ---------------------------- paso 2: datos ---------------------------- */
  function prepararDatos() {
    const cliente = hayCliente();
    $('carritoAvisoInvitado').classList.toggle('d-none', cliente);
    $('carritoAvisoCliente').classList.toggle('d-none', !cliente);
    const sesion = (typeof cfGetSesionCliente === 'function') ? cfGetSesionCliente() : null;
    if (cliente && sesion) {
      $('carritoNombre').value = sesion.nombre || '';
      $('carritoCorreo').value = sesion.correo || '';
    }
    // Con sesión, nombre y correo son los de la cuenta (el servidor los toma de la sesión)
    $('carritoNombre').readOnly = cliente && !!sesion;
    $('carritoCorreo').readOnly = cliente && !!sesion;
  }

  function validarDatos() {
    const nombre = $('carritoNombre').value.trim();
    const correo = $('carritoCorreo').value.trim();
    const tel = $('carritoTelefono').value.trim();
    if (!hayCliente()) {
      if (nombre.length < 2) return 'Ingresa tu nombre.';
      if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(correo)) return 'Ingresa un correo válido.';
      if (!/^9\d{8}$/.test(tel)) return 'Ingresa un celular de 9 dígitos que empiece con 9.';
    } else if (tel && !/^9\d{8}$/.test(tel)) {
      return 'El celular debe tener 9 dígitos y empezar con 9.';
    }
    return '';
  }

  function prepararResumen() {
    const lista = leer();
    $('resNombre').textContent = $('carritoNombre').value.trim() || 'tu cuenta';
    $('resCantidad').textContent = cantidadTotal(lista) + (cantidadTotal(lista) === 1 ? ' unidad' : ' unidades');
    $('resTotal').textContent = dinero(total(lista));
  }

  /* ---------------------------- modal ---------------------------- */
  function abrirModal() {
    const el = $('modalCarrito');
    if (!el || !window.bootstrap) return;
    $('carritoExito').classList.add('d-none');
    irAPaso(1);
    bootstrap.Modal.getOrCreateInstance(el).show();
  }

  function siguiente() {
    if (procesando) return;
    if (paso === 1) {
      if (!leer().length) return;
      return irAPaso(2);
    }
    if (paso === 2) {
      const error = validarDatos();
      if (error) return alerta(error);
      return irAPaso(3);
    }
    const sel = document.querySelector('input[name="cfMetodo"]:checked');
    iniciarPago(sel ? sel.value : 'TARJETA');
  }

  /* ---------------------------- Culqi ---------------------------- */
  function cargarCulqi() {
    return new Promise((resolver, rechazar) => {
      if (window.Culqi) return resolver();
      const s = document.createElement('script');
      s.src = 'https://checkout.culqi.com/js/v4';
      s.onload = () => resolver();
      s.onerror = () => rechazar(new Error('No se pudo cargar Culqi'));
      document.head.appendChild(s);
    });
  }

  async function iniciarPago(metodo) {
    alerta('');
    try {
      if (!configCulqi) configCulqi = await cfApi('/api/pedidos/config');
      if (!configCulqi.activa) return alerta('La pasarela de pagos no está configurada.');
      await cargarCulqi();
    } catch (e) {
      return alerta('No se pudo conectar con la pasarela de pagos.');
    }
    metodoActual = metodo;
    // El monto del Checkout es solo informativo; el cobro real lo calcula el servidor.
    window.Culqi.publicKey = configCulqi.publicKey;
    window.Culqi.settings({
      title: 'Casa Forno Pago',
      currency: 'PEN',
      description: 'Pedido en línea',
      amount: Math.round(total(leer()) * 100)
    });
    window.Culqi.options({
      lang: 'es',
      installments: false,
      paymentMethods: {
        tarjeta: metodo === 'TARJETA', yape: metodo === 'YAPE',
        bancaMovil: false, agente: false, billetera: false, cuotealo: false
      }
    });
    window.Culqi.open();
  }

  // Culqi llama a esta función global al terminar: con token (éxito) o con error.
  window.culqi = function () {
    if (window.Culqi.token) {
      const token = window.Culqi.token.id;
      window.Culqi.close();
      enviarPago(token);
    } else if (window.Culqi.error) {
      alerta(window.Culqi.error.user_message || 'No se pudo procesar el pago. Intenta de nuevo.');
    }
  };

  async function enviarPago(token) {
    procesando = true;
    pintarPie();
    alerta('');
    const cuerpo = {
      items: leer().map(l => ({ idProducto: l.id, cantidad: l.cantidad })),
      token: token,
      metodo: metodoActual,
      telefono: $('carritoTelefono').value.trim()
    };
    if (!hayCliente()) {
      cuerpo.nombre = $('carritoNombre').value.trim();
      cuerpo.correo = $('carritoCorreo').value.trim();
    }
    try {
      const pedido = await cfApi('/api/pedidos/pagar', { method: 'POST', body: cuerpo });
      if (!hayCliente()) {
        // Recuerda el pedido en este navegador para que el visitante lo vea en "Mis pedidos"
        try {
          const lista = JSON.parse(localStorage.getItem('cf_pedidos_invitado') || '[]');
          lista.unshift({ id: pedido.id, correo: cuerpo.correo });
          localStorage.setItem('cf_pedidos_invitado', JSON.stringify(lista.slice(0, 20)));
        } catch (e) { /* sin almacenamiento */ }
      }
      guardar([]);
      ['cfPaso1', 'cfPaso2', 'cfPaso3'].forEach(id => $(id).classList.add('d-none'));
      $('carritoExito').classList.remove('d-none');
      $('carritoExitoNumero').textContent = '#' + pedido.id + ' (' + dinero(pedido.total) + ')';
      $('carritoExitoDetalle').textContent = hayCliente()
        ? 'Puedes ver su detalle en "Mis pedidos".'
        : 'Guarda tu número de pedido. Podrás verlo en "Mis pedidos" con tu correo.';
      $('carritoVerPedidos').href = hayCliente() ? '/cliente/mis-pedidos' : '/mis-pedidos';
      $('carritoVerPedidos').classList.remove('d-none');
    } catch (e) {
      alerta(cfTextoError(e));
    } finally {
      procesando = false;
      pintar();
    }
  }

  /* ---------------------------- eventos (una sola vez) ---------------------------- */
  if (!window.__cfCarritoListo) {
    window.__cfCarritoListo = true;
    document.addEventListener('click', function (ev) {
      const t = ev.target;
      if (!t.closest) return;
      const agregarBtn = t.closest('.btn-agregar-carrito');
      if (agregarBtn) {
        agregar(agregarBtn.dataset.id, agregarBtn.dataset.nombre, agregarBtn.dataset.precio);
        agregarBtn.classList.add('active');
        setTimeout(() => agregarBtn.classList.remove('active'), 400);
        return;
      }
      if (t.closest('#btnCarrito')) return abrirModal();
      const mas = t.closest('[data-carrito-mas]');
      const menos = t.closest('[data-carrito-menos]');
      if (mas || menos) {
        const id = (mas || menos).dataset.carritoMas || (mas || menos).dataset.carritoMenos;
        const lista = leer();
        const linea = lista.find(l => String(l.id) === String(id));
        if (linea) linea.cantidad += mas ? 1 : -1;
        return guardar(lista.filter(l => l.cantidad > 0).map(l => ({ ...l, cantidad: Math.min(20, l.cantidad) })));
      }
      if (t.closest('#btnVaciarCarrito')) return guardar([]);
      if (t.closest('#carritoSiguiente')) return siguiente();
      if (t.closest('#carritoAtras')) return irAPaso(Math.max(1, paso - 1));
    });
    document.addEventListener('input', function (ev) {
      if (ev.target && ev.target.id === 'carritoTelefono') {
        ev.target.value = ev.target.value.replace(/\D/g, '').slice(0, 9);
      }
    });
  }
  document.addEventListener('DOMContentLoaded', pintar);
  pintar();
})();
