/* Estado de sesión del cliente en la barra lateral */
function cfGetSesionCliente() {
  return JSON.parse(sessionStorage.getItem('cf_sesion_cliente') || 'null');
}

function cfActualizarSidebarAuth() {
  const sesion = cfGetSesionCliente();
  const loggedOut = document.getElementById('sidebarAuthLoggedOut');
  const loggedIn = document.getElementById('sidebarAuthLoggedIn');
  const nombreEl = document.getElementById('sidebarUserNombre');

  if (!loggedOut || !loggedIn) return;

  if (sesion) {
    loggedOut.classList.add('d-none');
    loggedIn.classList.remove('d-none');
    if (nombreEl) nombreEl.textContent = sesion.nombre;
  } else {
    loggedOut.classList.remove('d-none');
    loggedIn.classList.add('d-none');
  }
}

document.addEventListener('DOMContentLoaded', function () {
  cfActualizarSidebarAuth();

  const logoutForm = document.getElementById('logoutClienteForm');
  if (logoutForm) {
    logoutForm.addEventListener('submit', function () {
      sessionStorage.removeItem('cf_sesion_cliente');
    });
  }
});
