import type { ReactNode } from 'react'
import { Card } from './Card'

type Props = {
  title: string
  children?: ReactNode
}

export function EmptyState({ title, children }: Props) {
  return (
    <Card className="text-center">
      <p className="font-medium">{title}</p>
      {children && <div className="mt-2 text-sm text-muted">{children}</div>}
    </Card>
  )
}
