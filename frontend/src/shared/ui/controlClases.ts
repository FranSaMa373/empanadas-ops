import { cn } from '../lib/cn'

/**
 * Controls: a cream field with a Line Strong border (3.6:1 on panel). 36px tall and 14px text
 * with a mouse; on coarse pointers 44px and 16px text, so iOS does not zoom the page on focus.
 * The height is a variable so a caller's own min-h (a textarea's) still wins. Focus turns the
 * border Brick and adds the global 2px ring.
 */
export const claseControl = cn(
  'min-h-(--alto-control) w-full rounded-control border border-line-strong bg-panel px-2.5 text-base text-ink',
  '[--alto-control:2.25rem] pointer-coarse:[--alto-control:2.75rem] pointer-coarse:px-3 pointer-coarse:text-input',
  'transition-colors duration-150 hover:border-soft focus-visible:border-accent',
  'disabled:cursor-not-allowed disabled:border-line disabled:bg-wash disabled:text-soft',
)
