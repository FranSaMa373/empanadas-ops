import { cn } from '../lib/cn'

/** Controls: 44px on phones, 38px from 640px; always 16px text so iOS does not zoom the page on focus. */
export const claseControl = cn(
  'min-h-11 w-full rounded-control border border-line-strong bg-panel px-3 text-input text-ink sm:min-h-9.5',
  'transition-colors duration-150 hover:border-soft focus-visible:border-accent',
  'disabled:cursor-not-allowed disabled:bg-wash disabled:text-soft',
)
