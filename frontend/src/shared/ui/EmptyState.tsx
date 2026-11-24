import type { ReactNode } from 'react'

type Props = {
  title: string
  icon?: ReactNode
  children?: ReactNode
  /** The next step, as a button or link. */
  action?: ReactNode
}

/**
 * An empty list says what goes here and what to do next, as a quiet inline block:
 * a small icon, the title and one line, the next step on the right when it fits.
 */
export function EmptyState({ title, icon, children, action }: Props) {
  return (
    <div className="flex flex-wrap items-center gap-x-3 gap-y-2 rounded-panel border border-dashed border-line-strong/50 px-3.5 py-3">
      {icon && (
        <span aria-hidden="true" className="shrink-0 text-soft [&_svg]:size-5">
          {icon}
        </span>
      )}
      <div className="min-w-0 flex-1 basis-48">
        <h2 className="text-base font-semibold">{title}</h2>
        {children && <div className="max-w-prose text-sm text-soft">{children}</div>}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  )
}
