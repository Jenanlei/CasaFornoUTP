function cfRutaVista(ruta) {
  return document.body.dataset.clienteView === 'true' ? `/cliente${ruta}` : ruta;
}

async function cfApi(url, opciones = {}) {
  const metodo = (opciones.method || 'GET').toUpperCase();
  const config = {
    method: metodo,
    headers: { 'Content-Type': 'application/json' }
  };
  const csrfToken = document.querySelector('meta[name="_csrf"]');
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]');
  if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(metodo) && csrfToken && csrfHeader) {
    config.headers[csrfHeader.content] = csrfToken.content;
  }
  if (opciones.body !== undefined) {
    config.body = JSON.stringify(opciones.body);
  }

  let resp;
  try {
    resp = await fetch(url, config);
  } catch (err) {
    throw { status: 0, errores: [], mensaje: 'No se pudo conectar con el servidor.' };
  }

  const datos = resp.status === 204 ? null : await resp.json().catch(() => null);

  if (!resp.ok) {
    throw {
      status: resp.status,
      errores: (datos && datos.errors) || [],      // 400 de validación: [{field, defaultMessage}]
      mensaje: (datos && datos.message) || 'Error inesperado'
    };
  }
  return datos;
}

// Convierte el error de cfApi en un texto legible para el usuario
function cfTextoError(e) {
  if (e.status === 400 && e.errores && e.errores.length) {
    return e.errores.map(x => x.defaultMessage).join('\n');
  }
  return e.mensaje || '¿Estas seguro de realizar esta acción?.';
}