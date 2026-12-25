import { useId, useState, type ReactNode } from 'react';
import { Plus } from 'lucide-react';
import { Field, fieldStyles } from '../Field';
import styles from './Autocomplete.module.css';

export interface AutocompleteOption {
  id: string;
  label: string;
  meta?: string;
  /** Photo or icon before the label. */
  media?: ReactNode;
}

export interface AutocompleteProps {
  label: ReactNode;
  optional?: boolean;
  hideLabel?: boolean;
  error?: string;
  helper?: ReactNode;
  query: string;
  onQueryChange: (q: string) => void;
  /** Max 6 shown (DESIGN §7.5). */
  options: AutocompleteOption[];
  onSelect: (option: AutocompleteOption) => void;
  /** Last item: "Add '[typed text]' as new item". */
  onCreate?: (text: string) => void;
  loading?: boolean;
  placeholder?: string;
  autoFocus?: boolean;
  onEnterWithoutSelection?: (text: string) => void;
  /** The list takes its own space instead of floating, for short sheets that would cut it off. */
  inlineList?: boolean;
}

/** Combobox with a listbox of max 6 results (WAI-ARIA combobox pattern). */
export function Autocomplete({ label, optional, hideLabel, error, helper, query, onQueryChange, options, onSelect, onCreate, loading, placeholder, autoFocus, onEnterWithoutSelection, inlineList }: AutocompleteProps) {
  const listId = useId();
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const shown = options.slice(0, 6);
  const trimmed = query.trim();
  const canCreate = Boolean(onCreate && trimmed.length > 0 && !shown.some((o) => o.label.toLowerCase() === trimmed.toLowerCase()));
  const total = shown.length + (canCreate ? 1 : 0);
  const expanded = open && trimmed.length > 0 && (total > 0 || Boolean(loading));

  const choose = (index: number) => {
    if (index < shown.length) onSelect(shown[index]);
    else if (canCreate && onCreate) onCreate(trimmed);
    setOpen(false);
    setActive(-1);
  };

  return (
    <Field label={label} optional={optional} hideLabel={hideLabel} error={error} helper={helper}>
      {({ id, describedBy, invalid }) => (
        <div className={styles.wrap}>
          <input
            id={id}
            role="combobox"
            aria-expanded={expanded}
            aria-controls={listId}
            aria-autocomplete="list"
            aria-activedescendant={expanded && active >= 0 ? `${listId}-${active}` : undefined}
            aria-describedby={describedBy}
            aria-invalid={invalid || undefined}
            autoComplete="off"
            autoFocus={autoFocus}
            placeholder={placeholder}
            className={`${fieldStyles.control} ${invalid ? fieldStyles.invalid : ''}`}
            value={query}
            onChange={(e) => {
              onQueryChange(e.target.value);
              setOpen(true);
              setActive(-1);
            }}
            onFocus={() => setOpen(true)}
            onBlur={() => setTimeout(() => setOpen(false), 120)}
            onKeyDown={(e) => {
              if (e.key === 'ArrowDown') {
                e.preventDefault();
                setOpen(true);
                setActive((a) => (total ? (a + 1) % total : -1));
              } else if (e.key === 'ArrowUp') {
                e.preventDefault();
                setActive((a) => (total ? (a - 1 + total) % total : -1));
              } else if (e.key === 'Enter') {
                if (expanded && active >= 0) {
                  e.preventDefault();
                  choose(active);
                } else if (onEnterWithoutSelection && trimmed) {
                  e.preventDefault();
                  onEnterWithoutSelection(trimmed);
                  setOpen(false);
                }
              } else if (e.key === 'Escape') {
                setOpen(false);
              }
            }}
          />
          {expanded ? (
            <ul id={listId} role="listbox" className={`${styles.list} ${inlineList ? styles.inline : ''}`}>
              {loading && shown.length === 0 ? (
                <li className={styles.status} role="presentation">
                  Searching…
                </li>
              ) : null}
              {shown.map((o, i) => (
                <li
                  key={o.id}
                  id={`${listId}-${i}`}
                  role="option"
                  aria-selected={i === active}
                  className={styles.option}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => choose(i)}
                >
                  {o.media}
                  <span className={styles.text}>
                    <span>{o.label}</span>
                    {o.meta ? <span className={styles.meta}>{o.meta}</span> : null}
                  </span>
                </li>
              ))}
              {canCreate ? (
                <li
                  id={`${listId}-${shown.length}`}
                  role="option"
                  aria-selected={active === shown.length}
                  className={`${styles.option} ${styles.create}`}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => choose(shown.length)}
                >
                  <Plus size={18} strokeWidth={1.75} aria-hidden />
                  Add ‘{trimmed}’ as new item
                </li>
              ) : null}
            </ul>
          ) : null}
        </div>
      )}
    </Field>
  );
}
