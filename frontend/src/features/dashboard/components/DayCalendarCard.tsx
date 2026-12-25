import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CircleCheck } from 'lucide-react';
import { DateStrip, InlineError, LinkButton, SkeletonRows, StatusText } from '@/design-system';
import { useToday } from '@/app/hooks/useToday';
import { useChoreOccurrences } from '@/features/homecare';
import { useDayTasks } from '@/features/tasks';
import { formatRelativeDate } from '@/lib/format/dates';
import { formatTime } from '@/lib/format/time';
import { useSessionState } from '@/lib/hooks/useSessionState';
import { lineup, toEntries } from '../dayEntries';
import { DashCard } from './DashCard';
import styles from './dashboard.module.css';

const MAX_ROWS = 4;

/** The week with a brief line-up of the chosen day, right under the greeting. */
export function DayCalendarCard() {
  const today = useToday();
  // Null follows today, also past midnight.
  const [picked, setPicked] = useState<string | null>(null);
  const [, setMyDayDate] = useSessionState('myday.date', today);
  const date = picked ?? today;
  const tasks = useDayTasks(date);
  const chores = useChoreOccurrences({ from: date, to: date, assignee: ['me'] });

  /** My Day opens on the day chosen here. */
  const select = (day: string) => {
    setPicked(day === today ? null : day);
    setMyDayDate(day);
  };

  const entries = toEntries(tasks.data ?? [], chores.data ?? []).filter((e) => e.dueDate === date);
  const shown = lineup(entries, MAX_ROWS);
  const hidden = entries.length - shown.length;
  const failed = [tasks, chores].filter((q) => q.error && !q.data);

  return (
    <DashCard id="calendar-h" title="Calendar" link={{ to: '/day', label: 'Open My Day' }}>
      <DateStrip selected={date} today={today} onSelect={select} />
      <div aria-live="polite">
        {failed.length ? (
          <InlineError message="Couldn't load this day." onRetry={() => failed.forEach((q) => void q.refetch())} />
        ) : tasks.isPending || chores.isPending ? (
          <SkeletonRows count={3} />
        ) : shown.length === 0 ? (
          <p className="t-small t-secondary" style={{ margin: 0 }}>
            Nothing planned for {date === today ? 'today' : formatRelativeDate(date, today)}.
          </p>
        ) : (
          <ol className={styles.agenda} aria-label={`Plan for ${formatRelativeDate(date, today)}`}>
            {shown.map((e) => (
              <li key={e.id} className={styles.agendaRow}>
                <span className={styles.agendaTime}>{e.time ? formatTime(e.time) : 'Anytime'}</span>
                <span className={styles.agendaText}>
                  <Link to={e.kind === 'task' ? `/day/task/${e.id}` : '/homecare'} className={e.done ? styles.agendaDone : styles.agendaLink}>
                    {e.title}
                  </Link>
                  {e.done ? (
                    <CircleCheck size={16} strokeWidth={1.75} className={styles.agendaTick} role="img" aria-label="Done" />
                  ) : e.overdue ? (
                    <StatusText tone="danger">Overdue</StatusText>
                  ) : e.kind === 'chore' ? (
                    <span className="t-small t-secondary">Chore</span>
                  ) : null}
                </span>
              </li>
            ))}
          </ol>
        )}
      </div>
      {hidden > 0 ? (
        <div>
          <LinkButton variant="ghost" size="sm" to="/day">
            {hidden} more
          </LinkButton>
        </div>
      ) : null}
    </DashCard>
  );
}
