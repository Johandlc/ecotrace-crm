// Portada por rol: sólo lo que a cada usuario le sirve, en un vistazo.
//  · LECTOR  → cómo está el aire, el cumplimiento y qué alertas hay (sin detalle operativo).
//  · ANALISTA→ su trabajo de hoy: hallazgos atrasados, quejas sin respuesta, permisos por vencer, alertas urgentes.
//  · ADMIN   → salud de la operación y del sistema: cumplimiento, alertas urgentes, usuarios e integraciones.
import { useEffect, useMemo, useState } from 'react'
import { motion } from 'motion/react'
import { Wind, ShieldCheck, Bell, TriangleAlert, MessageSquare, CalendarClock, UserCog, Shuffle, Upload, Plus, Activity, ArrowRight, CheckCircle2, Map as MapIcon, FileText } from 'lucide-react'
import { Area, AreaChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { useStore } from '../store'
import { AnimatedNumber, Card, fadeUp, spring } from '../components/ui'
import { FuenteBtn } from '../components/Fuentes'
import { NIVELES, promediosNormativos } from '../lib/alerts'
import { AQ_LEVELS, aqLevel, ago, daysUntil, fmt } from '../lib/params'
import { puedeVerRuta, rolDe } from '../lib/menu'

const D = 86400000
const saludo = () => { const h = new Date().getHours(); return h < 12 ? 'Buenos días' : h < 19 ? 'Buenas tardes' : 'Buenas noches' }
const promedio = (a) => (a.length ? a.reduce((x, y) => x + y, 0) / a.length : null)

/** Indicador compacto; si el rol puede abrir la página, toda la tarjeta es un enlace. */
function Kpi({ i, icon: Icon, label, value, suffix, decimals, hint, tone = 'neutral', to, rol, color }) {
  const enlace = to && puedeVerRuta(rol, to)
  const contenido = (
    <Card tone={tone} hover={enlace} custom={i} className="h-full p-4">
      <div className="flex items-start justify-between"><p className="text-xs font-medium opacity-80">{label}</p><Icon className="size-4 opacity-60" /></div>
      <p className="mt-2 text-3xl font-semibold tracking-tight" style={color ? { color } : undefined}>
        {typeof value === 'number' ? <AnimatedNumber value={value} decimals={decimals} /> : value}
        {suffix && <span className="ml-1 text-base font-medium opacity-60">{suffix}</span>}
      </p>
      {hint && <p className="mt-1 text-xs opacity-70">{hint}</p>}
    </Card>
  )
  return enlace ? <a href={`#/${to}`} className="block">{contenido}</a> : contenido
}

function Prioridades({ items, vacio }) {
  return (
    <Card className="p-5">
      <p className="mb-3 font-semibold">Lo más importante ahora</p>
      {items.length ? (
        <ul className="space-y-2">
          {items.slice(0, 5).map((it, k) => (
            <motion.li key={it.id} initial={{ opacity: 0, x: -10 }} animate={{ opacity: 1, x: 0, transition: { delay: 0.1 + k * 0.05 } }}>
              <a href={it.to ? `#/${it.to}` : undefined} className={`group flex items-center gap-3 rounded-xl border border-line px-3 py-2.5 ${it.to ? 'hover:bg-stone-50' : ''}`}>
                <span className="size-2.5 shrink-0 rounded-full" style={{ background: NIVELES[it.nivel]?.color }} />
                <span className="min-w-0 flex-1"><span className="block truncate text-sm font-medium">{it.titulo}</span>{it.detalle && <span className="block truncate text-xs text-muted">{it.detalle}</span>}</span>
                {it.to && <ArrowRight className="size-4 shrink-0 text-muted transition group-hover:translate-x-0.5" />}
              </a>
            </motion.li>
          ))}
        </ul>
      ) : (
        <p className="flex items-center gap-2 py-6 text-sm text-muted"><CheckCircle2 className="size-5 text-int-500" />{vacio}</p>
      )}
    </Card>
  )
}

/** Tendencia de 30 días del PM2.5 promedio de la ciudad (REMMAQ oficial). */
function TendenciaAire() {
  const { api } = useStore()
  const [serie, setSerie] = useState(null)
  useEffect(() => {
    api.dataset('remmaq').then((r) => {
      const porDia = {}
      Object.values(r.daily.pm2_5).forEach((s) => s.forEach(([dia, v]) => { if (v != null) (porDia[dia] ||= []).push(v) }))
      setSerie(Object.entries(porDia).map(([dia, v]) => ({ dia: +dia, v: promedio(v) })).sort((a, b) => a.dia - b.dia).slice(-30))
    }).catch(() => setSerie([]))
  }, [api])
  return (
    <Card className="p-5">
      <div className="mb-2 flex items-start justify-between gap-2">
        <div><p className="font-semibold">Aire de Quito · últimos 30 días</p><p className="text-xs text-muted">PM2.5 promedio diario de la red (µg/m³). Línea verde: guía de salud OMS.</p></div>
        <FuenteBtn ids={['remmaq', 'oms']} />
      </div>
      <div className="h-44">
        {serie?.length > 0 && (
          <ResponsiveContainer>
            <AreaChart data={serie} margin={{ left: -22, right: 6, top: 6 }}>
              <defs><linearGradient id="g-inicio" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#2a8f6a" stopOpacity={0.35} /><stop offset="1" stopColor="#2a8f6a" stopOpacity={0} /></linearGradient></defs>
              <XAxis dataKey="dia" tickFormatter={(t) => new Date(t).toLocaleDateString('es', { day: 'numeric', month: 'short' })} tick={{ fontSize: 10, fill: '#6b6a66' }} axisLine={false} tickLine={false} minTickGap={30} />
              <YAxis tick={{ fontSize: 10, fill: '#6b6a66' }} axisLine={false} tickLine={false} />
              <Tooltip contentStyle={{ borderRadius: 10, fontSize: 12 }} labelFormatter={(t) => new Date(t).toLocaleDateString('es', { weekday: 'short', day: 'numeric', month: 'long' })} formatter={(v) => [`${fmt(v, 1)} µg/m³`, 'PM2.5']} />
              <ReferenceLine y={15} stroke="#2a8f6a" strokeDasharray="4 3" />
              <Area type="monotone" dataKey="v" stroke="#0f6b4f" strokeWidth={2} fill="url(#g-inicio)" animationDuration={900} />
            </AreaChart>
          </ResponsiveContainer>
        )}
      </div>
    </Card>
  )
}

function Atajos({ items }) {
  return (
    <Card className="p-5">
      <p className="mb-3 font-semibold">Atajos</p>
      <div className="grid gap-2">
        {items.map((a, k) => (
          <motion.a key={a.to} href={`#/${a.to}`} initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0, transition: { delay: 0.15 + k * 0.05 } }} whileHover={{ x: 4 }}
            className="flex items-center gap-3 rounded-xl border border-line px-3 py-2.5 hover:bg-stone-50">
            <span className="grid size-8 place-items-center rounded-lg bg-int-50 text-int-700"><a.icon className="size-4" /></span>
            <span className="flex-1 text-sm font-medium">{a.label}</span><ArrowRight className="size-4 text-muted" />
          </motion.a>
        ))}
      </div>
    </Card>
  )
}

function ActividadReciente({ actividad }) {
  return (
    <Card className="p-5">
      <p className="mb-3 font-semibold">Actividad reciente</p>
      <ul className="space-y-2.5">
        {actividad.slice(0, 6).map((a) => (
          <li key={a.id} className="flex gap-2.5 text-sm">
            <span className={`mt-1.5 size-2 shrink-0 rounded-full ${{ int: 'bg-int-500', ext: 'bg-ext-500', danger: 'bg-danger' }[a.tone] || 'bg-stone-400'}`} />
            <span className="min-w-0 flex-1"><span className="line-clamp-2">{a.text}</span><span className="text-xs text-muted">{a.user && a.user !== 'sistema' ? `@${a.user} · ` : ''}{ago(a.ts)}</span></span>
          </li>
        ))}
      </ul>
    </Card>
  )
}

export default function Inicio() {
  const { data, sesion, pendientes, api, mode } = useStore()
  const rol = rolDe(sesion)
  const [usuarios, setUsuarios] = useState(null)
  useEffect(() => {
    if (rol === 'ADMIN' && mode === 'api') api.usuarios.listar().then(setUsuarios).catch(() => setUsuarios([]))
  }, [rol, mode, api])

  const r = useMemo(() => {
    const ahora = Date.now()
    // Aire: promedio 24 h del último dato oficial REMMAQ de cada estación.
    const pm = promediosNormativos(data.readings).filter((x) => x.origen === 'oficial' && x.param === 'pm2_5')
    const aire = promedio(pm.map((x) => x.avg))
    const aireTs = pm.reduce((m, x) => Math.max(m, x.ts), 0)
    const vigentes = data.requirements.filter((q) => !q.expires || q.expires > ahora)
    const vencidos = data.requirements.filter((q) => q.expires && q.expires <= ahora)
    const porVencer = data.requirements.filter((q) => q.expires && q.expires > ahora && q.expires - ahora <= 30 * D)
    const abiertos = data.findings.filter((f) => f.status !== 'cerrado')
    const atrasados = abiertos.filter((f) => f.due && f.due < ahora)
    const quejas = data.complaints.filter((c) => c.status !== 'cerrada')
    const quejasViejas = quejas.filter((c) => ahora - c.ts > 7 * D)
    const urgentes = pendientes.filter((a) => a.level === 'critica' || a.level === 'alta')
    const lotes = data.ingestLog.filter((l) => l.ts > ahora - 7 * D)
    const evaluados = lotes.reduce((s, l) => s + l.received - (l.duplicates || 0), 0)
    const aceptados = lotes.reduce((s, l) => s + l.accepted, 0)
    return {
      aire, aireNivel: aqLevel('pm2_5', aire), aireTs, cumplimiento: (vigentes.length / Math.max(1, data.requirements.length)) * 100,
      vigentes, vencidos, porVencer, abiertos, atrasados, quejas, quejasViejas, urgentes, lotes, calidad: evaluados ? (aceptados / evaluados) * 100 : null,
      rechazos: lotes.filter((l) => l.rejected > 0),
    }
  }, [data, pendientes])

  const nivel = r.aireNivel != null ? AQ_LEVELS[r.aireNivel] : null
  const aireKpi = { icon: Wind, label: 'Aire en Quito', value: nivel?.label ?? 'Sin datos', color: nivel?.color, to: 'mapa',
    hint: r.aire != null ? `PM2.5 ${fmt(r.aire, 1)} µg/m³ · ${new Date(r.aireTs).toLocaleDateString('es', { day: 'numeric', month: 'short' })}` : null }
  const alertaItem = (a) => ({ id: a.id, nivel: a.level, titulo: a.title, detalle: a.fuente, to: 'tableros' })

  let kpis, prioridades, lateral, resumen
  if (rol === 'LECTOR') {
    resumen = `El aire está ${nivel ? nivel.label.toLowerCase() : 'sin datos recientes'} y ${pendientes.length ? `hay ${pendientes.length} alerta${pendientes.length > 1 ? 's' : ''} por revisar` : 'no hay alertas pendientes'}.`
    kpis = [
      aireKpi,
      { icon: ShieldCheck, label: 'Permisos y normas al día', value: r.cumplimiento, suffix: '%', hint: `${r.vigentes.length} de ${data.requirements.length} vigentes`, tone: 'int' },
      { icon: Bell, label: 'Alertas', value: pendientes.length, hint: `${r.urgentes.length} urgentes`, to: 'tableros', tone: r.urgentes.length ? 'ext' : 'neutral' },
      { icon: TriangleAlert, label: 'Hallazgos abiertos', value: r.abiertos.length, hint: r.atrasados.length ? `${r.atrasados.length} atrasados` : 'ninguno atrasado' },
    ]
    prioridades = pendientes.slice(0, 3).map(alertaItem)
    lateral = <TendenciaAire />
  } else if (rol === 'ANALISTA') {
    const tareas = r.atrasados.length + r.quejasViejas.length + r.porVencer.length + r.vencidos.length + r.urgentes.length
    resumen = tareas ? `Tienes ${tareas} pendiente${tareas > 1 ? 's' : ''} que requieren acción.` : 'No tienes pendientes urgentes. Buen trabajo.'
    kpis = [
      { icon: Bell, label: 'Alertas urgentes', value: r.urgentes.length, hint: `${pendientes.length} alertas en total`, to: 'tableros', tone: r.urgentes.length ? 'ext' : 'neutral' },
      { icon: TriangleAlert, label: 'Hallazgos atrasados', value: r.atrasados.length, hint: `${r.abiertos.length} abiertos`, to: 'hallazgos', tone: r.atrasados.length ? 'warn' : 'neutral' },
      { icon: MessageSquare, label: 'Quejas sin responder', value: r.quejasViejas.length, hint: `${r.quejas.length} abiertas · más de 7 días`, to: 'relaciones' },
      { icon: CalendarClock, label: 'Permisos por vencer', value: r.porVencer.length + r.vencidos.length, hint: `${r.vencidos.length} vencidos · ${r.porVencer.length} en 30 días`, to: 'cumplimiento', tone: r.vencidos.length ? 'warn' : 'neutral' },
    ]
    prioridades = [
      ...r.vencidos.map((q) => ({ id: `v-${q.id}`, nivel: 'alta', titulo: `Venció: ${q.title}`, detalle: 'Iniciar la renovación', to: 'cumplimiento' })),
      ...r.atrasados.map((f) => ({ id: `h-${f.id}`, nivel: 'media', titulo: f.title, detalle: `Hallazgo atrasado ${-daysUntil(f.due)} días · ${f.owner}`, to: 'hallazgos' })),
      ...r.urgentes.filter((a) => a.kind !== 'cumplimiento').map(alertaItem),
      ...r.quejasViejas.map((c) => ({ id: `q-${c.id}`, nivel: 'media', titulo: c.subject, detalle: `Queja sin respuesta desde ${ago(c.ts)}`, to: 'relaciones' })),
      ...r.porVencer.map((q) => ({ id: `p-${q.id}`, nivel: 'info', titulo: q.title, detalle: `Vence en ${daysUntil(q.expires)} días`, to: 'cumplimiento' })),
    ]
    lateral = <Atajos items={[
      { to: 'fuentes', label: 'Cargar resultados de laboratorio', icon: Upload },
      { to: 'hallazgos', label: 'Registrar o cerrar hallazgos', icon: Plus },
      { to: 'monitoreo', label: 'Revisar series de monitoreo', icon: Activity },
      { to: 'mapa', label: 'Ver el mapa de Quito', icon: MapIcon },
    ]} />
  } else {
    const bloqueados = (usuarios || []).filter((u) => u.bloqueado)
    resumen = `${r.urgentes.length ? `${r.urgentes.length} alerta${r.urgentes.length > 1 ? 's' : ''} urgente${r.urgentes.length > 1 ? 's' : ''}` : 'Sin alertas urgentes'} · cumplimiento al ${fmt(r.cumplimiento, 0)} %.`
    kpis = [
      { icon: ShieldCheck, label: 'Cumplimiento', value: r.cumplimiento, suffix: '%', hint: r.vencidos.length ? `${r.vencidos.length} permiso(s) vencido(s)` : 'sin permisos vencidos', to: 'cumplimiento', tone: r.vencidos.length ? 'warn' : 'int' },
      { icon: Bell, label: 'Alertas urgentes', value: r.urgentes.length, hint: `${pendientes.length} pendientes en total`, to: 'tableros', tone: r.urgentes.length ? 'ext' : 'neutral' },
      { icon: UserCog, label: 'Usuarios activos', value: usuarios ? usuarios.filter((u) => u.activo).length : '—', hint: usuarios ? `${bloqueados.length} bloqueado(s)` : mode === 'api' ? 'cargando…' : 'modo local', to: 'usuarios', tone: bloqueados.length ? 'warn' : 'neutral' },
      { icon: Shuffle, label: 'Integraciones (7 días)', value: r.calidad ?? '—', decimals: 1, suffix: r.calidad != null ? '%' : '', hint: `${r.lotes.length} lotes · ${r.rechazos.length} con rechazos`, to: 'integracion' },
    ]
    prioridades = [
      ...r.vencidos.map((q) => ({ id: `v-${q.id}`, nivel: 'alta', titulo: `Permiso vencido: ${q.title}`, detalle: 'Riesgo de sanción', to: 'cumplimiento' })),
      ...pendientes.filter((a) => a.level === 'critica' && a.kind !== 'cumplimiento').map(alertaItem),
      ...bloqueados.map((u) => ({ id: `u-${u.id}`, nivel: 'media', titulo: `Cuenta bloqueada: @${u.username}`, detalle: 'Puedes desbloquearla en Usuarios', to: 'usuarios' })),
      ...r.urgentes.filter((a) => a.level === 'alta' && a.kind !== 'cumplimiento').map(alertaItem),
      ...r.rechazos.slice(0, 2).map((l) => ({ id: `l-${l.id}`, nivel: 'info', titulo: `${l.label}: ${l.rejected} registro(s) rechazado(s)`, detalle: ago(l.ts), to: 'integracion' })),
    ]
    lateral = <ActividadReciente actividad={data.activity} />
  }

  return (
    <>
      <motion.div variants={fadeUp} className="mb-6 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div>
          <p className="text-sm font-medium text-int-700">{saludo()}, {sesion?.nombre?.split(' ')[0]}</p>
          <h1 className="mt-0.5 text-2xl font-semibold tracking-tight md:text-3xl">{resumen}</h1>
          <p className="mt-1 text-sm text-muted">{sesion?.rolDescripcion} · {new Date().toLocaleDateString('es', { weekday: 'long', day: 'numeric', month: 'long' })}</p>
        </div>
        {nivel && (
          <motion.a href={puedeVerRuta(rol, 'mapa') ? '#/mapa' : undefined} initial={{ opacity: 0, scale: 0.9 }} animate={{ opacity: 1, scale: 1 }} transition={{ ...spring, delay: 0.2 }}
            className="inline-flex items-center gap-2 self-start rounded-full px-4 py-2 text-sm font-semibold text-white shadow-lg md:self-auto" style={{ background: nivel.color }}>
            <Wind className="size-4" />Aire {nivel.label.toLowerCase()} · {nivel.hint}
          </motion.a>
        )}
      </motion.div>

      <motion.div variants={{ show: { transition: { staggerChildren: 0.06 } } }} className="mb-6 grid grid-cols-2 gap-3 lg:grid-cols-4">
        {kpis.map((k, i) => <Kpi key={k.label} i={i} rol={rol} {...k} />)}
      </motion.div>

      <div className="grid gap-6 lg:grid-cols-5">
        <div className="lg:col-span-3"><Prioridades items={prioridades} vacio="Nada urgente por ahora." /></div>
        <div className="lg:col-span-2">{lateral}</div>
      </div>

      {rol === 'LECTOR' && (
        <div className="mt-6 flex flex-wrap gap-2">
          <a href="#/mapa" className="inline-flex items-center gap-2 rounded-xl bg-ink px-4 py-2 text-sm font-medium text-white"><MapIcon className="size-4" />Ver el mapa</a>
          <a href="#/reportes" className="inline-flex items-center gap-2 rounded-xl border border-line bg-white px-4 py-2 text-sm font-medium"><FileText className="size-4" />Ver reportes</a>
        </div>
      )}
    </>
  )
}
