import { useState } from 'react';
import { Plus } from 'lucide-react';
import { Button, InlineError, LinkButton, ProgressBar, SectionHeading, SkeletonRows } from '@/design-system';
import { useToday } from '@/app/hooks/useToday';
import { ChoreRow, useChoreOccurrences, useToggleChore } from '@/features/homecare';
import { CookedConfirmationSheet } from '@/features/recipes';
import { TaskFormSheet, TaskRow, useDayTasks, useToggleTask } from '@/features/tasks';
import { useLinger } from '@/lib/hooks/useLinger';
import { toEntries, type DayEntry } from '../dayEntries';
import { DashCard } from './DashCard';
import styles from './dashboard.module.css';

const MAX_OPEN = 6;

/** Everything to tick off today: overdue first, then by time, then anytime. Finished ones fold away below. */
export function TodoCard() {
  const today = useToday();
  const tasks = useDayTasks(today);
  const chores = useChoreOccurrences({ from: today, to: today, assignee: ['me'] });
  const toggleTask = useToggleTask();
  const toggleChore = useToggleChore();
  const { held, hold, release } = useLinger<'open'>();
  const [adding, setAdding] = useState(false);
  const [doneOpen, setDoneOpen] = useState(false);

  const entries = toEntries(tasks.data ?? [], chores.data ?? []);
  const isListedOpen = (e: DayEntry) => !e.done || held[e.id] === 'open';
  const open = entries.filter(isListedOpen).sort((a, b) => Number(b.overdue) - Number(a.overdue));
  const finished = entries.filter((e) => !isListedOpen(e));
  const doneCount = entries.filter((e) => e.done).length;
  const failed = [tasks, chores].filter((q) => q.error && !q.data);

  const toggle = (e: DayEntry, done: boolean) => {
    const options = { onError: () => release(e.id) };
    if (done) hold(e.id, 'open');
    else release(e.id);
    if (e.kind === 'task') {
      if (done) toggleTask.markDone(e.id, { ...options, mealPlanId: e.task.mealPlanId });
      else toggleTask.reopen(e.id);
    } else if (done) toggleChore.markDone(e.id, options);
    else toggleChore.reopen(e.id);
  };

  const row = (e: DayEntry) =>
    e.kind === 'task' ? (
      <TaskRow key={e.id} task={e.task} today={today} onToggle={(d) => toggle(e, d)} />
    ) : (
      <ChoreRow key={e.id} occurrence={e.chore} today={today} showChoreIcon showDate={e.chore.dueDate !== today} onToggle={(d) => toggle(e, d)} />
    );

  return (
    <DashCard
      id="todo-h"
      title="To-do list"
      flush
      action={
        <Button variant="ghost" size="sm" icon={Plus} onClick={() => setAdding(true)}>
          Add task
        </Button>
      }
    >
      {failed.length ? (
        <div className={styles.inset}>
          <InlineError message="Couldn't load your to-do list." onRetry={() => failed.forEach((q) => void q.refetch())} />
        </div>
      ) : tasks.isPending || chores.isPending ? (
        <SkeletonRows count={4} />
      ) : entries.length === 0 ? (
        <p className={`t-small t-secondary ${styles.inset}`}>Nothing to do today. Add a task to get started.</p>
      ) : (
        <>
          <div className={`${styles.inset} ${styles.progress}`}>
            <span className="t-small">
              <span className="t-strong">
                {doneCount} of {entries.length}
              </span>{' '}
              done
            </span>
            <ProgressBar value={Math.round((doneCount / entries.length) * 100)} label="To-do list progress" />
          </div>
          {open.length ? (
            <ul className={styles.list} aria-label="To do">
              {open.slice(0, MAX_OPEN).map(row)}
            </ul>
          ) : (
            <p className={`t-small t-secondary ${styles.inset}`}>Everything for today is done.</p>
          )}
          {open.length > MAX_OPEN ? (
            <div className={styles.inset}>
              <LinkButton variant="ghost" size="sm" to="/day">
                {open.length - MAX_OPEN} more in My Day
              </LinkButton>
            </div>
          ) : null}
          {finished.length ? (
            <div>
              <div className={`${styles.inset} ${styles.completed}`}>
                <SectionHeading title="Completed" count={finished.length} level={3} first collapsible={{ expanded: doneOpen, onToggle: () => setDoneOpen((o) => !o), controls: 'todo-done' }} />
              </div>
              {doneOpen ? (
                <ul id="todo-done" className={styles.list} aria-label="Completed">
                  {finished.map(row)}
                </ul>
              ) : null}
            </div>
          ) : null}
        </>
      )}
      <TaskFormSheet open={adding} onOpenChange={setAdding} defaultDate={today} />
      <CookedConfirmationSheet mealPlanId={toggleTask.cookedMealPlanId} onClose={toggleTask.closeCooked} />
    </DashCard>
  );
}
