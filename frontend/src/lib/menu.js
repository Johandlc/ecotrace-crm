// Qué ve cada rol en el menú (y a qué páginas puede entrar).
// Principio: mostrar sólo lo que a ese usuario le sirve para decidir o trabajar; lo demás queda en "Más".
//  · LECTOR (gerencia / consulta): estado general, mapa, alertas y reportes.
//  · ANALISTA (operación diaria): su trabajo — monitoreo, hallazgos, cumplimiento, quejas y carga de datos.
//  · ADMIN: gestión (hallazgos, cumplimiento, reportes) y administración (usuarios, estado de las integraciones).
export const MENU = {
  LECTOR: [
    { grupo: 'Principal', items: ['inicio', 'mapa', 'tableros', 'reportes'] },
  ],
  ANALISTA: [
    { grupo: 'Principal', items: ['inicio', 'mapa', 'tableros'] },
    { grupo: 'Mi trabajo', items: ['hallazgos', 'monitoreo', 'cumplimiento', 'relaciones', 'fuentes'] },
  ],
  ADMIN: [
    { grupo: 'Principal', items: ['inicio', 'mapa', 'tableros'] },
    { grupo: 'Gestión', items: ['hallazgos', 'cumplimiento', 'reportes'] },
    { grupo: 'Administración', items: ['usuarios', 'integracion'] },
  ],
}

/** Páginas secundarias: accesibles desde el apartado plegable "Más", no en el menú principal. */
export const MAS = {
  LECTOR: ['datos'],
  ANALISTA: ['nucleo', 'reportes', 'datos'],
  ADMIN: ['monitoreo', 'relaciones', 'fuentes', 'nucleo', 'flujo', 'datos'],
}

/** Nombre del ítem según el rol (el mismo módulo se explica distinto a quien lo usa). */
export const ETIQUETAS = {
  inicio: 'Inicio', mapa: 'Mapa de Quito', tableros: 'Alertas', reportes: 'Reportes', hallazgos: 'Hallazgos',
  monitoreo: 'Monitoreo', cumplimiento: 'Permisos y normas', relaciones: 'Quejas y comunidad', fuentes: 'Cargar datos',
  usuarios: 'Usuarios y roles', integracion: 'Estado de integraciones', nucleo: 'Núcleo de datos', flujo: 'Flujo de datos',
  datos: 'Fuentes de información',
}

export const rolDe = (sesion) => (MENU[sesion?.rol] ? sesion.rol : 'LECTOR')

/** ¿El rol puede abrir esta página? (menú + "Más"). */
export function puedeVerRuta(rol, id) {
  const r = MENU[rol] ? rol : 'LECTOR'
  return MENU[r].some((g) => g.items.includes(id)) || MAS[r].includes(id)
}
