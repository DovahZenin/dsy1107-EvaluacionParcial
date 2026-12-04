import { CONFIG } from './config.js';

/**
 * Cliente de los servicios de streaming (EP5). No pasan por API Gateway:
 * analitica-service y admin-kafka-service corren en local y son herramientas
 * de operación, no endpoints de negocio autenticados.
 */
async function pedir(base, endpoint, options = {}) {
  try {
    const respuesta = await fetch(`${base}${endpoint}`, {
      headers: { 'Content-Type': 'application/json' },
      ...options,
    });
    const data = await respuesta.json().catch(() => ({}));
    return { ok: respuesta.ok, status: respuesta.status, data };
  } catch (error) {
    return { ok: false, status: 0, data: { message: error.message } };
  }
}

export const obtenerResumen = () =>
  pedir(CONFIG.analiticaUrl, '/api/analitica/resumen');

export const obtenerEstadoAnalitica = () =>
  pedir(CONFIG.analiticaUrl, '/api/analitica/estado');

export const simularEvento = (tipo, usuarioId) =>
  pedir(
    CONFIG.analiticaUrl,
    `/api/analitica/simular?tipo=${encodeURIComponent(tipo)}&usuarioId=${encodeURIComponent(usuarioId)}`,
    { method: 'POST' },
  );

export const listarTopicos = () => pedir(CONFIG.adminKafkaUrl, '/topicos');

export const listarGrupos = () => pedir(CONFIG.adminKafkaUrl, '/grupos');
