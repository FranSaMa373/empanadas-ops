import type { ReactNode } from 'react'

type Props = {
  title: string
  icon?: ReactNode
  children?: ReactNode
  /** The next step, as a button or link. */
  action?: ReactNode
}

/** An empty list says what goes here and what to do next. */
export function EmptyState({ title, icon, children, action }: Props) {
  return (
    <div className="flex flex-col items-start gap-3 rounded-slip border-2 border-dashed border-rule-strong bg-sheet p-6 sm:items-center sm:p-10 sm:text-center">
      {icon && <div className="text-carbon">{icon}</div>}
      <h2 className="text-lg font-bold">{title}</h2>
      {children && <div className="max-w-prose text-base text-soft">{children}</div>}
      {action && <div className="mt-1">{action}</div>}
    </div>
  )
}
