import { cn } from '../lib/cn'

/** Controls are 16px so iOS does not zoom the page on focus. */
export const claseControl = cn(
  'min-h-11 w-full rounded-control border border-line-strong bg-panel px-3 text-input text-ink',
  'transition-colors duration-150 focus-visible:border-accent',
  'disabled:cursor-not-allowed disabled:bg-wash disabled:text-soft',
)
