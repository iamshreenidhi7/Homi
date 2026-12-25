import { useMemo, useState } from 'react';
import { CircleAlert, CalendarCheck, ListChecks, Plus } from 'lucide-react';
import type { ChoreOccurrence, Task } from '@/api/contract';
import { Button, DateStrip, EmptyState, ErrorState, Fab, ListContainer, LoadingState, PageHeader, SectionHeading, SkeletonRows } from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { NotificationBell } from '@/features/notifications';
import { ChoreRow, useChoreOccurrences, useToggleChore } from '@/features/homecare';
import { CookedConfirmationSheet } from '@/features/recipes';
import { PageMenu } from '@/components/PageMenu';
import { errorMessage } from '@/lib/errors/messages';
import { formatFullDate, formatRelativeDate } from '@/lib/format/dates';
import { useHighlight } from '@/lib/hooks/useHighlight';
import { useLinger } from '@/lib/hooks/useLinger';
import { useSessionState } from '@/lib/hooks/useSessionState';
import { useDayTasks } from '../api/queries';
import { RescheduleSheet } from '../components/RescheduleSheet';
import { TaskFormSheet } from '../components/TaskFormSheet';
import { TaskRow } from '../components/TaskRow';
import { useToggleTask } from '../hooks/useToggleTask';
import styles from '../components/tasks.module.css';

const PRIORITY_ORDER = { HIGH: 0, MEDIUM: 1, LOW: 2 } as const;

type Group = 'overdue' | 'timed' | 'anytime' | 'completed';
type Entry = { kind: 'task'; task: Task; time: string | null } | { kind: 'chore'; chore: ChoreOccurrence; time: string | null };

const idOf = (e: Entry) => (e.kind === 'task' ? e.task.id : e.chore.id);

function byTime(a: Entry, b: Entry) {
  const ta = a.time ?? '99:99';
  const tb = b.time ?? '99:99';
  if (ta !== tb) return ta.localeCompare(tb);
  const pa = a.kind === 'task' ? PRIORITY_ORDER[a.task.priority] : 1;
  const pb = b.kind === 'task' ? PRIORITY_ORDER[b.task.priority] : 1;
  return pa - pb;
}

/** S8 My Day (DESIGN §15.3, FR-TASK-02): Overdue, Today, Anytime and Completed groups for the selected date. */
export function MyDayPage() {
  const today = useToday();
  // The selected date persists during the session (DESIGN §8.6).
  const [date, setDate] = useSessionState('myday.date', today);
  const [formOpen, setFormOpen] = useState<null | 'new' | 'template'>(null);
  const [rescheduling, setRescheduling] = useState<Task | null>(null);
  const [completedOpen, setCompletedOpen] = useState(false);
  const { highlightedId, highlight } = useHighlight();
  const toggleTask = useToggleTask();
  const toggleChore = useToggleChore();
  const { held, hold, release } = useLinger<Group>();

  const tasks = useDayTasks(date);
  const chores = useChoreOccurrences({ from: date, to: date, assignee: ['me'] });

  const groups = useMemo(() => {
    const entries: Entry[] = [
      ...(tasks.data ?? []).map((t) => ({ kind: 'task' as const, task: t, time: t.dueTime })),
      ...(chores.data ?? []).map((c) => ({ kind: 'chore' as const, chore: c, time: c.dueTime })),
    ];
    const isDone = (e: Entry) => (e.kind === 'task' ? e.task.status === 'DONE' : e.chore.status === 'DONE');
    const isOverdue = (e: Entry) => (e.kind === 'task' ? e.task.isOverdue : e.chore.isOverdue || e.chore.status === 'MISSED');
    const groupOf = (e: Entry): Group => (isDone(e) ? held[idOf(e)] ?? 'completed' : isOverdue(e) ? 'overdue' : e.time ? 'timed' : 'anytime');
    const inGroup = (g: Group) => entries.filter((e) => groupOf(e) === g);
    return {
      overdue: inGroup('overdue').sort(byTime),
      timed: inGroup('timed').sort(byTime),
      anytime: inGroup('anytime').sort(byTime),
      completed: inGroup('completed'),
    };
  }, [tasks.data, chores.data, held]);

  const toggle = (e: Entry, group: Group, done: boolean) => {
    const id = idOf(e);
    const options = { onError: () => release(id), onReopened: () => highlight(id) };
    if (done) hold(id, group);
    else release(id);
    if (e.kind === 'task') {
      if (done) toggleTask.markDone(id, { ...options, mealPlanId: e.task.mealPlanId });
      else toggleTask.reopen(id);
    } else if (done) toggleChore.markDone(id, options);
    else toggleChore.reopen(id);
  };

  const renderEntry = (group: Group) => (e: Entry) =>
    e.kind === 'task' ? (
      <TaskRow
        key={e.task.id}
        task={e.task}
        today={today}
        highlighted={highlightedId === e.task.id}
        onToggle={(d) => toggle(e, group, d)}
        onReschedule={() => setRescheduling(e.task)}
      />
    ) : (
      <ChoreRow
        key={e.chore.id}
        occurrence={e.chore}
        today={today}
        highlighted={highlightedId === e.chore.id}
        showChoreIcon
        showDate={e.chore.dueDate !== date}
        onToggle={(d) => toggle(e, group, d)}
      />
    );

  const loading = tasks.isPending || chores.isPending;
  const error = tasks.error ?? chores.error;
  const isEmpty = !loading && !error && groups.overdue.length + groups.timed.length + groups.anytime.length + groups.completed.length === 0;
  const dayLabel = date === today ? 'Today' : formatRelativeDate(date, today);

  return (
    <div className={page.container}>
      <PageHeader
        title="My Day"
        subtitle={formatFullDate(date)}
        actions={
          <>
            <span className="hide-mobile">
              <Button variant="secondary" icon={ListChecks} onClick={() => setFormOpen('template')}>
                Use template
              </Button>
            </span>
            <NotificationBell />
            <PageMenu />
          </>
        }
        primaryAction={
          <Button variant="primary" icon={Plus} onClick={() => setFormOpen('new')}>
            Add task
          </Button>
        }
      >
        <DateStrip selected={date} today={today} onSelect={setDate} overdueDates={groups.overdue.length && date === today ? [today] : []} />
      </PageHeader>

      {loading ? (
        <LoadingState>
          <SkeletonRows count={6} />
        </LoadingState>
      ) : error ? (
        <ErrorState
          title="Couldn't load your day"
          reason={errorMessage(error)}
          onRetry={() => {
            void tasks.refetch();
            void chores.refetch();
          }}
        />
      ) : isEmpty ? (
        <EmptyState
          icon={CalendarCheck}
          title="Nothing planned for this day."
          description="Add a task, or start from a template like Laundry."
          action={
            <div className={page.row}>
              <Button variant="primary" icon={Plus} onClick={() => setFormOpen('new')}>
                Add task
              </Button>
              <Button variant="secondary" icon={ListChecks} onClick={() => setFormOpen('template')}>
                Use a template
              </Button>
            </div>
          }
        />
      ) : (
        <>
          {groups.overdue.length ? (
            <section className={styles.group} aria-labelledby="g-overdue">
              <SectionHeading id="g-overdue" title="Overdue" count={groups.overdue.length} icon={CircleAlert} tone="danger" first />
              <ListContainer>{groups.overdue.map(renderEntry('overdue'))}</ListContainer>
            </section>
          ) : null}
          {groups.timed.length ? (
            <section className={styles.group} aria-labelledby="g-today">
              <SectionHeading id="g-today" title={dayLabel} count={groups.timed.length} first={!groups.overdue.length} />
              <ListContainer>{groups.timed.map(renderEntry('timed'))}</ListContainer>
            </section>
          ) : null}
          {groups.anytime.length ? (
            <section className={styles.group} aria-labelledby="g-anytime">
              <SectionHeading id="g-anytime" title="Anytime" count={groups.anytime.length} first={!groups.overdue.length && !groups.timed.length} />
              <ListContainer>{groups.anytime.map(renderEntry('anytime'))}</ListContainer>
            </section>
          ) : null}
          {groups.completed.length ? (
            <section className={styles.group} aria-labelledby="g-done">
              <SectionHeading
                id="g-done"
                title="Completed"
                count={groups.completed.length}
                collapsible={{ expanded: completedOpen, onToggle: () => setCompletedOpen((o) => !o), controls: 'done-list' }}
              />
              {completedOpen ? <ListContainer id="done-list">{groups.completed.map(renderEntry('completed'))}</ListContainer> : null}
            </section>
          ) : null}
        </>
      )}

      <Fab label="Add task" onClick={() => setFormOpen('new')} />
      <TaskFormSheet
        open={formOpen !== null}
        onOpenChange={(o) => !o && setFormOpen(null)}
        startWithTemplate={formOpen === 'template'}
        defaultDate={date}
        onSaved={(t) => {
          if (t.dueDate && t.dueDate !== date) setDate(t.dueDate);
          highlight(t.id);
        }}
      />
      <RescheduleSheet task={rescheduling} onClose={() => setRescheduling(null)} />
      <CookedConfirmationSheet mealPlanId={toggleTask.cookedMealPlanId} onClose={toggleTask.closeCooked} />
    </div>
  );
}
