import { useRef } from 'react';
import { UserRound } from 'lucide-react';
import type { HouseholdMember, LocalDate, LocalTime, Recurrence, Weekday } from '@/api/contract';
import { Avatar, FilterChip, QuickPickChip, SegmentedControl, TextField, ChipGroup } from '@/design-system';
import { addDays, dayOfMonth, formatShortDate, nextWeekend, WEEKDAY_CODES, WEEKDAY_LABELS, weekdayCode } from '@/lib/format/dates';
import { FieldGroup } from './FieldGroup';
import styles from './forms.module.css';

// ---------- Due date + time (DESIGN §9.2: quick picks first, full picker second) ----------
export function DueDateField({
  date,
  onDateChange,
  today,
  allowNone = true,
  error,
}: {
  date: LocalDate | null;
  onDateChange: (d: LocalDate | null) => void;
  today: LocalDate;
  allowNone?: boolean;
  error?: string;
}) {
  const pickerRef = useRef<HTMLInputElement>(null);
  const tomorrow = addDays(today, 1);
  const weekend = nextWeekend(today);
  const isCustom = date !== null && ![today, tomorrow, weekend].includes(date);
  return (
    <FieldGroup legend="Date" error={error}>
      <ChipGroup label="Date">
        <QuickPickChip label="Today" current={date === today} onPick={() => onDateChange(today)} />
        <QuickPickChip label="Tomorrow" current={date === tomorrow} onPick={() => onDateChange(tomorrow)} />
        {weekend !== today && weekend !== tomorrow ? <QuickPickChip label="This weekend" current={date === weekend} onPick={() => onDateChange(weekend)} /> : null}
        <QuickPickChip
          label={isCustom && date ? formatShortDate(date) : 'Pick date'}
          current={isCustom}
          onPick={() => {
            const el = pickerRef.current;
            if (!el) return;
            if (typeof el.showPicker === 'function') el.showPicker();
            else el.focus();
          }}
        />
        {allowNone ? <QuickPickChip label="No date" current={date === null} onPick={() => onDateChange(null)} /> : null}
      </ChipGroup>
      <input
        ref={pickerRef}
        type="date"
        className="visually-hidden"
        tabIndex={-1}
        aria-hidden
        value={date ?? ''}
        min={addDays(today, -365)}
        onChange={(e) => onDateChange(e.target.value || null)}
      />
    </FieldGroup>
  );
}

export function TimeField({ value, onChange, error, label = 'Time', optional = true }: { value: LocalTime | null; onChange: (t: LocalTime | null) => void; error?: string; label?: string; optional?: boolean }) {
  return (
    <div className={styles.inline}>
      <TextField label={label} optional={optional} type="time" value={value ?? ''} onChange={(e) => onChange(e.target.value || null)} error={error} />
    </div>
  );
}

// ---------- Reminder (DESIGN §9.2) ----------
const REMINDER_OPTIONS: { value: number | null; label: string }[] = [
  { value: null, label: 'None' },
  { value: 0, label: 'At the time' },
  { value: 5, label: '5 min' },
  { value: 15, label: '15 min' },
  { value: 30, label: '30 min' },
  { value: 60, label: '60 min' },
];

export function ReminderField({ value, onChange, disabled }: { value: number | null; onChange: (v: number | null) => void; disabled?: boolean }) {
  return (
    <FieldGroup legend="Reminder" helper={disabled ? 'Set a time to get a reminder.' : 'Minutes before it is due.'}>
      <ChipGroup label="Reminder">
        {REMINDER_OPTIONS.map((o) => (
          <QuickPickChip key={o.label} label={o.label} current={!disabled && value === o.value} onPick={() => !disabled && onChange(o.value)} />
        ))}
      </ChipGroup>
    </FieldGroup>
  );
}

// ---------- Recurrence (DESIGN §9.2: Never · Daily · Weekly · Monthly · Custom) ----------
type RepeatKind = 'NONE' | 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'EVERY_N_DAYS';

export function RecurrenceField({
  value,
  onChange,
  anchorDate,
  error,
}: {
  value: Recurrence;
  onChange: (r: Recurrence) => void;
  /** Used for sensible defaults when switching to Weekly/Monthly. */
  anchorDate: LocalDate;
  error?: string;
}) {
  const kind = value.type as RepeatKind;
  return (
    <FieldGroup legend="Repeat" error={error}>
      <SegmentedControl<RepeatKind>
        label="Repeat"
        hideLabel
        value={kind}
        options={[
          { value: 'NONE', label: 'Never' },
          { value: 'DAILY', label: 'Daily' },
          { value: 'WEEKLY', label: 'Weekly' },
          { value: 'MONTHLY', label: 'Monthly' },
          { value: 'EVERY_N_DAYS', label: 'Custom' },
        ]}
        onChange={(k) => {
          if (k === 'WEEKLY') onChange({ type: 'WEEKLY', weekdays: value.weekdays?.length ? value.weekdays : [weekdayCode(anchorDate)] });
          else if (k === 'MONTHLY') onChange({ type: 'MONTHLY', monthDay: value.monthDay ?? Math.min(28, dayOfMonth(anchorDate)) });
          else if (k === 'EVERY_N_DAYS') onChange({ type: 'EVERY_N_DAYS', intervalDays: value.intervalDays ?? 2 });
          else onChange({ type: k });
        }}
      />
      {kind === 'WEEKLY' ? (
        <ChipGroup label="On these days">
          {WEEKDAY_CODES.map((d: Weekday) => {
            const selected = value.weekdays?.includes(d) ?? false;
            return (
              <FilterChip
                key={d}
                label={WEEKDAY_LABELS[d]}
                selected={selected}
                onToggle={() => {
                  const next = selected ? (value.weekdays ?? []).filter((w) => w !== d) : [...(value.weekdays ?? []), d];
                  onChange({ type: 'WEEKLY', weekdays: WEEKDAY_CODES.filter((w) => next.includes(w)) });
                }}
              />
            );
          })}
        </ChipGroup>
      ) : null}
      {kind === 'MONTHLY' ? (
        <div className={styles.inline}>
          <TextField
            label="Day of the month"
            type="number"
            inputMode="numeric"
            min={1}
            max={28}
            value={value.monthDay ?? ''}
            helper="1 to 28, so it happens every month."
            onChange={(e) => onChange({ type: 'MONTHLY', monthDay: Number(e.target.value) || undefined })}
          />
        </div>
      ) : null}
      {kind === 'EVERY_N_DAYS' ? (
        <div className={styles.inline}>
          <TextField
            label="Every how many days"
            type="number"
            inputMode="numeric"
            min={2}
            max={365}
            value={value.intervalDays ?? ''}
            onChange={(e) => onChange({ type: 'EVERY_N_DAYS', intervalDays: Number(e.target.value) || undefined })}
          />
        </div>
      ) : null}
    </FieldGroup>
  );
}

/** Shared check for recurrence fields; returns an error message or null. */
export function recurrenceError(r: Recurrence): string | null {
  if (r.type === 'WEEKLY' && !r.weekdays?.length) return 'Pick at least one day';
  if (r.type === 'MONTHLY' && !(r.monthDay && r.monthDay >= 1 && r.monthDay <= 28)) return 'Enter a day from 1 to 28';
  if (r.type === 'EVERY_N_DAYS' && !(r.intervalDays && r.intervalDays >= 2 && r.intervalDays <= 365)) return 'Enter a number from 2 to 365';
  return null;
}

// ---------- Assignee (DESIGN §9.2: avatar row plus "Unassigned") ----------
export function AssigneePicker({ members, value, onChange }: { members: HouseholdMember[]; value: string | null; onChange: (id: string | null) => void }) {
  return (
    <FieldGroup legend="Assign to" optional>
      <div role="radiogroup" aria-label="Assign to" className={styles.avatarPicker}>
        <button type="button" role="radio" aria-checked={value === null} className={styles.avatarOption} onClick={() => onChange(null)}>
          <span className={styles.unassigned} aria-hidden>
            <UserRound size={16} strokeWidth={1.75} />
          </span>
          Unassigned
        </button>
        {members.map((m) => (
          <button key={m.userId} type="button" role="radio" aria-checked={value === m.userId} className={styles.avatarOption} onClick={() => onChange(m.userId)}>
            <Avatar name={m.name} colourIndex={m.colourIndex} size={32} decorative />
            {m.isCurrentUser ? 'Me' : m.name.split(' ')[0]}
          </button>
        ))}
      </div>
    </FieldGroup>
  );
}

// ---------- Expiry (DESIGN §9.2) ----------
export function ExpiryField({ value, onChange, today, compact }: { value: LocalDate | null; onChange: (d: LocalDate | null) => void; today: LocalDate; compact?: boolean }) {
  const pickerRef = useRef<HTMLInputElement>(null);
  const options: { label: string; date: LocalDate | null }[] = [
    { label: 'No expiry', date: null },
    { label: '+3 days', date: addDays(today, 3) },
    { label: '+1 week', date: addDays(today, 7) },
    { label: '+1 month', date: addDays(today, 30) },
  ];
  const isCustom = value !== null && !options.some((o) => o.date === value);
  const chips = (
    <ChipGroup label="Expiry">
      {options.map((o) => (
        <QuickPickChip key={o.label} label={o.label} current={value === o.date} onPick={() => onChange(o.date)} />
      ))}
      <QuickPickChip
        label={isCustom && value ? formatShortDate(value) : 'Pick date'}
        current={isCustom}
        onPick={() => {
          const el = pickerRef.current;
          if (el && typeof el.showPicker === 'function') el.showPicker();
          else el?.focus();
        }}
      />
      <input
        ref={pickerRef}
        type="date"
        className="visually-hidden"
        tabIndex={-1}
        aria-hidden
        value={value ?? ''}
        min={addDays(today, -30)}
        onChange={(e) => onChange(e.target.value || null)}
      />
    </ChipGroup>
  );
  if (compact) return chips;
  return (
    <FieldGroup legend="Expiry date" optional>
      {chips}
    </FieldGroup>
  );
}
