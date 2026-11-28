import type { ReactNode } from 'react'

type Props = {
  title: string
  icon?: ReactNode
  children?: ReactNode
  /** The next step, as a button or link. */
  action?: ReactNode
}

/** An empty list says what goes here and what to do next: a quiet panel, the icon in a soft disc. */
export function EmptyState({ title, icon, children, action }: Props) {
  return (
    <div className="flex flex-col items-start gap-2.5 rounded-panel border border-line bg-panel p-5 sm:items-center sm:px-8 sm:py-10 sm:text-center">
      {icon && <div className="mb-1 grid size-11 place-items-center rounded-full bg-page text-soft">{icon}</div>}
      <h2 className="text-lg font-semibold">{title}</h2>
      {children && <div className="max-w-prose text-base text-soft">{children}</div>}
      {action && <div className="mt-1.5">{action}</div>}
    </div>
  )
}
