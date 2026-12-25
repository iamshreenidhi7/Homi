import type { ChoreOccurrence, LocalDate, Task } from '@/api/contract';

/** A task or a chore, in the one shape the dashboard's calendar, to-do list and day line share. */
export type DayEntry = { id: string; title: string; time: string | null; done: boolean; overdue: boolean; dueDate: LocalDate | null } & (
  | { kind: 'task'; task: Task }
  | { kind: 'chore'; chore: ChoreOccurrence }
);

const NO_TIME = '99:99';

/** Timed entries by time, then the ones without a time. */
export function byTime(a: DayEntry, b: DayEntry): number {
  return (a.time ?? NO_TIME).localeCompare(b.time ?? NO_TIME);
}

export function toEntries(tasks: Task[], chores: ChoreOccurrence[]): DayEntry[] {
  return [
    ...tasks.map((t) => ({ kind: 'task' as const, task: t, id: t.id, title: t.title, time: t.dueTime, done: t.status === 'DONE', overdue: t.status !== 'DONE' && t.isOverdue, dueDate: t.dueDate })),
    ...chores.map((c) => ({ kind: 'chore' as const, chore: c, id: c.id, title: c.title, time: c.dueTime, done: c.status === 'DONE', overdue: c.status !== 'DONE' && (c.isOverdue || c.status === 'MISSED'), dueDate: c.dueDate })),
  ].sort(byTime);
}

/** The first `max` entries of a day in time order. When there are too many, finished ones give way first. */
export function lineup(entries: DayEntry[], max: number): DayEntry[] {
  if (entries.length <= max) return entries;
  return [...entries.filter((e) => !e.done), ...entries.filter((e) => e.done)].slice(0, max).sort(byTime);
}
