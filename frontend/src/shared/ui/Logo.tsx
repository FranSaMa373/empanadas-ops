import { cn } from '../lib/cn'

/**
 * The shop's mark. PLACEHOLDER: the same drawing as the favicon until the real logo exists;
 * replacing public/favicon.svg (or this src) updates every place at once.
 * Decorative (empty alt): the shop's name is always written next to it.
 */
export function Logo({ className }: { className?: string }) {
  return (
    <img
      src="/favicon.svg"
      alt=""
      width={32}
      height={32}
      className={cn('size-8 shrink-0 rounded-control ring-1 ring-rail-line', className)}
    />
  )
}
