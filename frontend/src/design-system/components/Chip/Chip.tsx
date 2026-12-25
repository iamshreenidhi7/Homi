import type { ReactNode } from 'react';
import { Check, X } from 'lucide-react';
import { Button } from '../Button';
import styles from './Chip.module.css';

export interface FilterChipProps {
  label: string;
  selected: boolean;
  onToggle: () => void;
  /** Leading element instead of the check (e.g. an avatar). */
  leading?: ReactNode;
  count?: number;
}

/** Filter chip: selected shows primary soft fill and a leading check (DESIGN §7.7). */
export function FilterChip({ label, selected, onToggle, leading, count }: FilterChipProps) {
  return (
    <button
      type="button"
      aria-pressed={selected}
      className={[styles.chip, selected ? styles.selected : '', leading ? styles.avatarChip : ''].join(' ')}
      onClick={onToggle}
    >
      {leading ?? (selected ? <Check size={16} strokeWidth={2} aria-hidden /> : null)}
      {label}
      {count !== undefined ? <>{' '}<span className="tabular">{count}</span></> : null}
    </button>
  );
}

export interface QuickPickChipProps {
  label: string;
  onPick: () => void;
  /** Quick-pick chips are never "selected"; this marks the current value for screen readers only. */
  current?: boolean;
}

/** Shortcut above an input ("Today", "+15 min"). Never shows a selected state visually unless current. */
export function QuickPickChip({ label, onPick, current }: QuickPickChipProps) {
  return (
    <button type="button" className={[styles.chip, current ? styles.selected : ''].join(' ')} aria-pressed={current} onClick={onPick}>
      {label}
    </button>
  );
}

export interface InputChipProps {
  label: string;
  onRemove: () => void;
}

/** Selected value in a multi-select field, with a remove button. */
export function InputChip({ label, onRemove }: InputChipProps) {
  return (
    <span className={`${styles.chip} ${styles.input}`}>
      {label}
      <button type="button" className={styles.remove} aria-label={`Remove ${label}`} onClick={onRemove}>
        <X size={16} strokeWidth={1.75} aria-hidden />
      </button>
    </span>
  );
}

export interface ChipRowProps {
  label: string;
  children: ReactNode;
  /** Shows "Clear filters" at the end when true (DESIGN §7.7). */
  showClear?: boolean;
  onClear?: () => void;
  /** Stays one scrollable row on every screen, for a long list of chips. */
  oneRow?: boolean;
}

/** One scrollable row on mobile; wraps on tablet and up. */
export function ChipRow({ label, children, showClear, onClear, oneRow }: ChipRowProps) {
  return (
    <div role="group" aria-label={label} className={`${styles.row} ${oneRow ? styles.oneRow : ''}`}>
      {children}
      {showClear && onClear ? (
        <Button variant="ghost" size="sm" onClick={onClear}>
          Clear filters
        </Button>
      ) : null}
    </div>
  );
}

/** Wrapping chip group used inside forms (occasions, seasons, weekdays). */
export function ChipGroup({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div role="group" aria-label={label} className={styles.wrap}>
      {children}
    </div>
  );
}
