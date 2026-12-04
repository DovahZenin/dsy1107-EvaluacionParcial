import { useCallback, useEffect, useState } from 'react';
import {
  listarGrupos,
  listarTopicos,
  obtenerResumen,
  simularEvento,
} from './streaming.js';

const TIPOS = ['VACACIONES', 'PERMISO_ADMINISTRATIVO', 'LICENCIA_MEDICA', 'TRABAJO_REMOTO'];

const tarjeta = {
  background: '#1f2433',
  border: '1px solid #2e3448',
  borderRadius: '8px',
  padding: '0.9rem 1rem',
  minWidth: '120px',
};

/**
 * Vista de streaming: resumen agregado por Kafka, eventos recientes,
 * topicos (particiones/replicas/cleanup) y lag de los consumer groups.
 * Se refresca sola cada 5 s para mostrar el flujo en vivo.
 */
// eslint-disable-next-line react/prop-types
export default function StreamingPanel({ usuarioId }) {
  const [resumen, setResumen] = useState(null);
  const [topicos, setTopicos] = useState([]);
  const [grupos, setGrupos] = useState([]);
  const [error, setError] = useState(null);
  const [simulando, setSimulando] = useState(false);
  const [tipo, setTipo] = useState('VACACIONES');

  const cargar = useCallback(async () => {
    const [r, t, g] = await Promise.all([
      obtenerResumen(),
      listarTopicos(),
      listarGrupos(),
    ]);

    if (r.ok) setResumen(r.data);
    if (t.ok) setTopicos(t.data);
    if (g.ok) setGrupos(g.data);

    if (!r.ok && !t.ok && !g.ok) {
      setError(
        'No se pudo contactar analitica-service (8084) ni admin-kafka-service (8082). ' +
          'Levanta los servicios y el cluster Kafka.',
      );
    } else {
      setError(null);
    }
  }, []);

  useEffect(() => {
    cargar();
    const id = setInterval(cargar, 5000);
    return () => clearInterval(id);
  }, [cargar]);

  const handleSimular = async () => {
    setSimulando(true);
    const res = await simularEvento(tipo, usuarioId || 'usuario-demo');
    setSimulando(false);
    if (!res.ok) {
      setError(`No se pudo simular el evento (${res.status}): ${res.data?.message ?? ''}`);
      return;
    }
    // El consumidor tarda unos ms; el refresco automatico lo termina de mostrar.
    setTimeout(cargar, 1200);
  };

  return (
    <section>
      <h3>Streaming y analítica (Kafka)</h3>
      {error && <p style={{ color: '#ff6b6b' }}>{error}</p>}

      <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '1rem' }}>
        <div style={tarjeta}>
          <div style={{ fontSize: '0.8rem', color: '#9aa4b2' }}>Eventos</div>
          <strong style={{ fontSize: '1.6rem' }}>{resumen?.totalEventos ?? 0}</strong>
        </div>
        <div style={tarjeta}>
          <div style={{ fontSize: '0.8rem', color: '#9aa4b2' }}>Creadas</div>
          <strong style={{ fontSize: '1.6rem' }}>{resumen?.creadas ?? 0}</strong>
        </div>
        <div style={tarjeta}>
          <div style={{ fontSize: '0.8rem', color: '#9aa4b2' }}>Evaluadas</div>
          <strong style={{ fontSize: '1.6rem' }}>{resumen?.evaluadas ?? 0}</strong>
        </div>
        <div style={tarjeta}>
          <div style={{ fontSize: '0.8rem', color: '#9aa4b2' }}>Eliminadas</div>
          <strong style={{ fontSize: '1.6rem' }}>{resumen?.eliminadas ?? 0}</strong>
        </div>
      </div>

      <div style={{ display: 'flex', gap: '2rem', flexWrap: 'wrap', marginBottom: '1rem' }}>
        <div>
          <strong>Por tipo</strong>
          <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', marginTop: '0.4rem' }}>
            {Object.entries(resumen?.porTipo ?? {}).map(([k, v]) => (
              <span key={k} style={{ border: '1px solid #2e3448', borderRadius: '12px', padding: '0.2rem 0.6rem', fontSize: '0.85rem' }}>
                {k}: {v}
              </span>
            ))}
            {Object.keys(resumen?.porTipo ?? {}).length === 0 && (
              <span style={{ color: '#9aa4b2' }}>sin datos</span>
            )}
          </div>
        </div>
        <div>
          <strong>Por estado</strong>
          <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', marginTop: '0.4rem' }}>
            {Object.entries(resumen?.porEstado ?? {}).map(([k, v]) => (
              <span key={k} style={{ border: '1px solid #2e3448', borderRadius: '12px', padding: '0.2rem 0.6rem', fontSize: '0.85rem' }}>
                {k}: {v}
              </span>
            ))}
            {Object.keys(resumen?.porEstado ?? {}).length === 0 && (
              <span style={{ color: '#9aa4b2' }}>sin datos</span>
            )}
          </div>
        </div>
      </div>

      <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', marginBottom: '1.5rem' }}>
        <select value={tipo} onChange={(e) => setTipo(e.target.value)}>
          {TIPOS.map((t) => (
            <option key={t} value={t}>{t}</option>
          ))}
        </select>
        <button
          onClick={handleSimular}
          disabled={simulando}
          style={{ background: '#2f5bea', color: '#fff', border: 'none', padding: '0.5rem 1rem', borderRadius: '4px', cursor: 'pointer' }}
        >
          {simulando ? 'Publicando…' : 'Simular evento Kafka'}
        </button>
        <span style={{ color: '#9aa4b2', fontSize: '0.85rem' }}>
          {resumen?.ultimaActualizacion
            ? `Última actualización: ${resumen.ultimaActualizacion}`
            : 'Aún no llegan eventos'}
        </span>
      </div>

      <h4>Tópicos</h4>
      <table border="1" cellPadding="8" style={{ width: '100%', borderCollapse: 'collapse', border: '1px solid #2e3448', marginBottom: '1.5rem' }}>
        <thead style={{ background: '#1f2433' }}>
          <tr>
            <th>Nombre</th>
            <th>Particiones</th>
            <th>Réplicas</th>
            <th>Cleanup</th>
            <th>Retención (ms)</th>
          </tr>
        </thead>
        <tbody>
          {topicos.map((t) => (
            <tr key={t.nombre}>
              <td>{t.nombre}</td>
              <td>{t.particiones}</td>
              <td>{t.replicas}</td>
              <td>{t.configuraciones?.['cleanup.policy'] ?? '-'}</td>
              <td>{t.configuraciones?.['retention.ms'] ?? '-'}</td>
            </tr>
          ))}
          {topicos.length === 0 && (
            <tr><td colSpan="5" style={{ color: '#9aa4b2' }}>Sin tópicos (¿cluster Kafka arriba?)</td></tr>
          )}
        </tbody>
      </table>

      <h4>Consumer groups</h4>
      <table border="1" cellPadding="8" style={{ width: '100%', borderCollapse: 'collapse', border: '1px solid #2e3448', marginBottom: '1.5rem' }}>
        <thead style={{ background: '#1f2433' }}>
          <tr>
            <th>Grupo</th>
            <th>Estado</th>
            <th>Miembros</th>
            <th>Lag total</th>
            <th>Tópicos</th>
          </tr>
        </thead>
        <tbody>
          {grupos.map((g) => (
            <tr key={g.grupo}>
              <td>{g.grupo}</td>
              <td>{g.estado}</td>
              <td>{g.miembros}</td>
              <td style={{ color: g.lagTotal > 0 ? '#ffb020' : '#4ade80' }}>{g.lagTotal}</td>
              <td>{g.topicos?.join(', ') || '-'}</td>
            </tr>
          ))}
          {grupos.length === 0 && (
            <tr><td colSpan="5" style={{ color: '#9aa4b2' }}>Sin grupos (¿servicios consumidores arriba?)</td></tr>
          )}
        </tbody>
      </table>

      <h4>Eventos recientes</h4>
      <table border="1" cellPadding="8" style={{ width: '100%', borderCollapse: 'collapse', border: '1px solid #2e3448' }}>
        <thead style={{ background: '#1f2433' }}>
          <tr>
            <th>Evento</th>
            <th>Solicitud</th>
            <th>Tipo</th>
            <th>Estado</th>
            <th>Usuario</th>
            <th>Timestamp</th>
          </tr>
        </thead>
        <tbody>
          {(resumen?.eventosRecientes ?? []).map((e, i) => (
            <tr key={`${e.solicitudId}-${i}`}>
              <td>{e.evento}</td>
              <td>{e.solicitudId}</td>
              <td>{e.tipo}</td>
              <td>{e.estado}</td>
              <td>{e.usuarioId}</td>
              <td>{e.timestamp}</td>
            </tr>
          ))}
          {(resumen?.eventosRecientes ?? []).length === 0 && (
            <tr><td colSpan="6" style={{ color: '#9aa4b2' }}>Sin eventos todavía</td></tr>
          )}
        </tbody>
      </table>
    </section>
  );
}
