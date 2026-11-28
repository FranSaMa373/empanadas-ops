import { cn } from '../lib/cn'

/**
 * Controls: a cream field with a Line Strong border (3.6:1 on panel), 44px tall at every
 * width and always 16px text so iOS does not zoom the page on focus. Focus turns the border
 * Brick and adds the global 2px ring.
 */
export const claseControl = cn(
  'min-h-11 w-full rounded-control border border-line-strong bg-panel px-3 text-input text-ink',
  'transition-colors duration-150 hover:border-soft focus-visible:border-accent',
  'disabled:cursor-not-allowed disabled:border-line disabled:bg-wash disabled:text-soft',
)
