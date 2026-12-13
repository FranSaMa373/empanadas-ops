import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'

/** The two published demo users (S3); both share the same password. */
const USUARIOS_DEMO = [
  { id: 'duenio', etiqueta: 'Entrar como Dueño', email: 'duenio@demo.com' },
  { id: 'empleado', etiqueta: 'Entrar como Empleado', email: 'empleado@demo.com' },
] as const

const PASSWORD_DEMO = 'empanadas123'

export type UsuarioDemo = (typeof USUARIOS_DEMO)[number]['id']

type Props = {
  /** Logs in with the given demo user; the login page owns the request and its errors. */
  onEntrar: (usuario: UsuarioDemo, email: string, password: string) => void
  /** The demo user being logged in, or `'otro'` while the form is sending. */
  enviando: UsuarioDemo | 'otro' | null
  error: string | null
}

/**
 * One-click demo login (S5), only in builds with VITE_DEMO_MODE=true. A separate panel under the
 * login card, never nested in it (Flat Panel Rule).
 */
export function PanelDemo({ onEntrar, enviando, error }: Props) {
  return (
    <section aria-labelledby="demo-titulo" className="mt-4 rounded-panel border border-line bg-panel p-5 sm:p-6">
      <h2 id="demo-titulo" className="text-base font-semibold">
        Demo
      </h2>
      <p className="mt-1 text-sm text-soft">Probá el sistema con un usuario de ejemplo. El empleado no ve costos ni compras.</p>
      <p className="mt-2 text-sm">
        Contraseña: <span className="font-semibold">{PASSWORD_DEMO}</span>
      </p>

      <div className="mt-4 space-y-2">
        {USUARIOS_DEMO.map((u) => (
          <Button
            key={u.id}
            variant="secondary"
            className="w-full"
            disabled={enviando !== null}
            onClick={() => onEntrar(u.id, u.email, PASSWORD_DEMO)}
          >
            {enviando === u.id ? 'Ingresando…' : u.etiqueta}
          </Button>
        ))}
      </div>

      {error && <Alert className="mt-3">{error}</Alert>}

      <p className="mt-3 text-xs text-soft">
        La primera carga puede tardar alrededor de 1 minuto: el servidor gratuito se está despertando.
      </p>
    </section>
  )
}
