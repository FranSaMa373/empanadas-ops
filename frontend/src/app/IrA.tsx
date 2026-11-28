import { useEffect, useId, useMemo, useRef, useState } from 'react'
import type { KeyboardEvent, ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { cn } from '../shared/lib/cn'

export type Destino = { to: string; label: string; grupo: string; icono: ReactNode }

const normalizar = (texto: string) =>
  texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .trim()

const esMac = typeof navigator !== 'undefined' && /Mac|iPhone|iPad/.test(navigator.platform)

function IconoBuscar({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false" className={className} fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="11" cy="11" r="6.5" />
      <path d="m20 20-4.2-4.2" />
    </svg>
  )
}

/**
 * "Ir a…" (Ctrl/⌘ K): a small combobox over the sidebar's tabs. It only jumps between the existing
 * screens the user can open; it searches nothing on the server.
 */
export function IrA({ destinos }: { destinos: Destino[] }) {
  const navigate = useNavigate()
  const inputRef = useRef<HTMLInputElement>(null)
  const id = useId()
  const idLista = `${id}-lista`
  const [texto, setTexto] = useState('')
  const [abierto, setAbierto] = useState(false)
  const [activo, setActivo] = useState(0)

  const filtrados = useMemo(() => {
    const buscado = normalizar(texto)
    if (!buscado) return destinos
    return destinos.filter((d) => normalizar(d.label).includes(buscado) || normalizar(d.grupo).includes(buscado))
  }, [destinos, texto])

  // Ctrl K / ⌘ K focuses the field from anywhere (only while it is on screen: desktop).
  useEffect(() => {
    function onKeyDown(event: globalThis.KeyboardEvent) {
      if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 'k') return
      const input = inputRef.current
      if (!input || input.offsetParent === null) return
      event.preventDefault()
      input.focus()
      input.select()
      setAbierto(true)
    }
    document.addEventListener('keydown', onKeyDown)
    return () => document.removeEventListener('keydown', onKeyDown)
  }, [])

  function ir(destino: Destino) {
    navigate(destino.to)
    setTexto('')
    setAbierto(false)
    setActivo(0)
    // Hand the keyboard to the new screen.
    document.getElementById('contenido')?.focus()
  }

  function onKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    const n = filtrados.length
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault()
        if (!abierto) setAbierto(true)
        else if (n) setActivo((i) => (i + 1) % n)
        break
      case 'ArrowUp':
        event.preventDefault()
        if (!abierto) setAbierto(true)
        else if (n) setActivo((i) => (i - 1 + n) % n)
        break
      case 'Enter': {
        const elegido = filtrados[activo]
        if (abierto && elegido) {
          event.preventDefault()
          ir(elegido)
        }
        break
      }
      case 'Escape':
        event.preventDefault()
        if (abierto) setAbierto(false)
        else setTexto('')
        break
    }
  }

  const visible = abierto && destinos.length > 0
  const idActivo = visible && filtrados[activo] ? `${id}-op-${activo}` : undefined

  return (
    <div className="relative w-72 shrink-0">
      <label
        className={cn(
          'flex h-9 items-center gap-2 rounded-control border border-line-strong bg-panel pr-1.5 pl-2.5 text-soft',
          'focus-within:border-accent focus-within:outline-2 focus-within:outline-offset-2 focus-within:outline-focus',
        )}
      >
        <IconoBuscar className="size-4.5 shrink-0" />
        <span className="sr-only">Ir a una sección</span>
        <input
          ref={inputRef}
          type="text"
          role="combobox"
          aria-autocomplete="list"
          aria-expanded={visible}
          aria-controls={idLista}
          aria-activedescendant={idActivo}
          aria-keyshortcuts="Control+K Meta+K"
          autoComplete="off"
          spellCheck={false}
          placeholder="Ir a…"
          value={texto}
          onChange={(event) => {
            setTexto(event.target.value)
            setActivo(0)
            setAbierto(true)
          }}
          onFocus={() => setAbierto(true)}
          onBlur={() => setAbierto(false)}
          onKeyDown={onKeyDown}
          className="min-w-0 flex-1 bg-transparent text-base text-ink placeholder:text-soft focus-visible:outline-none"
        />
        <kbd
          aria-hidden="true"
          className="rounded-[4px] border border-line bg-page px-1.5 text-xs font-semibold text-soft"
        >
          {esMac ? '⌘ K' : 'Ctrl K'}
        </kbd>
      </label>

      <div
        className={cn(
          'absolute top-full right-0 left-0 z-30 mt-1 overflow-hidden rounded-panel border border-line bg-panel py-1 shadow-popover',
          !visible && 'hidden',
        )}
      >
        <ul id={idLista} role="listbox" aria-label="Secciones">
          {filtrados.map((destino, i) => (
            <li
              key={destino.to}
              id={`${id}-op-${i}`}
              role="option"
              aria-selected={i === activo}
              // Keep the focus in the field so the list does not close before the click lands.
              onMouseDown={(event) => event.preventDefault()}
              onMouseMove={() => setActivo(i)}
              onClick={() => ir(destino)}
              className={cn(
                'mx-1 flex min-h-9 cursor-pointer items-center gap-2.5 rounded-control px-2.5 text-base',
                i === activo ? 'bg-wash text-ink' : 'text-ink',
              )}
            >
              <span className="text-soft">{destino.icono}</span>
              <span className="font-medium">{destino.label}</span>
              {destino.grupo && <span className="ml-auto text-xs text-soft">{destino.grupo}</span>}
            </li>
          ))}
        </ul>
        {filtrados.length === 0 && <p className="px-3.5 py-2 text-sm text-soft">Sin resultados</p>}
      </div>
    </div>
  )
}
