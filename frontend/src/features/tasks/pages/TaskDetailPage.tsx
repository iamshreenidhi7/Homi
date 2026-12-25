import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { CalendarClock, CookingPot, Pencil, Repeat, Trash2 } from 'lucide-react';
import type { Task, TaskStep } from '@/api/contract';
import {
  Badge,
  Button,
  Card,
  Checkbox,
  ConfirmDialog,
  ErrorState,
  LinkButton,
  ListContainer,
  ListRow,
  LoadingState,
  PageHeader,
  ProgressBar,
  SectionHeading,
  SegmentedControl,
  SkeletonRows,
  useToast,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { CookedConfirmationSheet } from '@/features/recipes';
import { isApiError } from '@/lib/errors/ApiError';
import { errorMessage } from '@/lib/errors/messages';
import { PRIORITY_LABELS, formatRecurrence } from '@/lib/format/labels';
import { dueState, formatWhen } from '@/lib/format/time';
import { useDeleteTask, useTask } from '../api/queries';
import { RescheduleSheet } from '../components/RescheduleSheet';
import { TaskFormSheet } from '../components/TaskFormSheet';
import { WashingMachineOffer } from '../components/WashingMachineOffer';
import { useToggleTask } from '../hooks/useToggleTask';
import styles from '../components/tasks.module.css';

/** S10 Task detail (DESIGN §15.3). Steps unlock in order (FR-TASK-05/06). */
export function TaskDetailPage() {
  const { id = '' } = useParams();
  const query = useTask(id);
  if (query.isPending) {
    return (
      <div className={page.container}>
        <PageHeader title="Task" back="/day" />
        <LoadingState>
          <SkeletonRows count={4} />
        </LoadingState>
      </div>
    );
  }
  if (query.error || !query.data) {
    const notFound = isApiError(query.error) && (query.error.status === 404 || query.error.status === 403);
    return (
      <div className={page.container}>
        <PageHeader title="Task" back="/day" />
        <ErrorState
          kind={notFound ? 'notFound' : 'error'}
          title={notFound ? 'This item no longer exists.' : "Couldn't load this task"}
          reason={notFound ? undefined : errorMessage(query.error)}
          onRetry={notFound ? undefined : () => void query.refetch()}
          action={notFound ? <LinkButton to="/day">Back to My Day</LinkButton> : undefined}
        />
      </div>
    );
  }
  return <TaskDetail task={query.data} />;
}

function TaskDetail({ task }: { task: Task }) {
  const today = useToday();
  const navigate = useNavigate();
  const toast = useToast();
  const toggle = useToggleTask();
  const del = useDeleteTask();
  const [editing, setEditing] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [deleteScope, setDeleteScope] = useState<'THIS' | 'SERIES'>('THIS');
  const [rescheduling, setRescheduling] = useState(false);

  const done = task.status === 'DONE';
  const due = dueState(task.dueDate, task.dueTime, task.isOverdue && !done);
  const hasSteps = task.steps.length > 0;
  const recurring = task.recurrence.type !== 'NONE';

  const completeId = (targetId: string) => toggle.markDone(targetId, { mealPlanId: task.mealPlanId });
  const reopenId = (targetId: string) => toggle.reopen(targetId);

  const previousStep = (step: TaskStep) => task.steps.filter((s) => s.order < step.order && s.status === 'PENDING').at(-1);

  return (
    <div className={page.container}>
      <PageHeader title={task.title} documentTitle={task.title} back="/day" />
      <div className={page.stack}>
        <div className={styles.detailMeta}>
          {task.dueDate || task.dueTime ? (
            <span className={styles.metaIcon}>
              <CalendarClock size={16} strokeWidth={1.75} aria-hidden />
              {formatWhen(task.dueDate, task.dueTime, today)}
            </span>
          ) : (
            <span>Anytime</span>
          )}
          {due.kind === 'overdue' && !done ? <Badge tone="danger">{due.label}</Badge> : null}
          {recurring ? (
            <span className={styles.metaIcon}>
              <Repeat size={16} strokeWidth={1.75} aria-hidden />
              {formatRecurrence(task.recurrence)}
            </span>
          ) : null}
          <Badge tone={task.priority === 'HIGH' ? 'danger' : 'neutral'}>{PRIORITY_LABELS[task.priority]} priority</Badge>
          {done ? <Badge tone="success">Done</Badge> : null}
        </div>

        {task.isOverdue && !done ? (
          <div>
            <Button variant="secondary" onClick={() => setRescheduling(true)}>
              Reschedule
            </Button>
          </div>
        ) : null}

        {task.mealPlanId ? (
          <Card>
            <div className={page.spread}>
              <span className={styles.metaIcon}>
                <CookingPot size={20} strokeWidth={1.75} aria-hidden />
                Planned meal
              </span>
              <LinkButton variant="ghost" size="sm" to="/kitchen/meals">
                Open meal plan
              </LinkButton>
            </div>
          </Card>
        ) : null}

        {hasSteps ? (
          <section aria-labelledby="steps-heading">
            <SectionHeading id="steps-heading" title="Steps" first />
            <p className="t-small t-secondary" aria-live="polite">
              {task.stepProgress.done} of {task.stepProgress.total} done
            </p>
            <div style={{ margin: 'var(--space-2) 0 var(--space-3)' }}>
              <ProgressBar value={(task.stepProgress.done / Math.max(1, task.stepProgress.total)) * 100} label="Step progress" />
            </div>
            <ListContainer label="Steps">
              {task.steps.map((s) => {
                const prev = previousStep(s);
                return (
                  <ListRow
                    key={s.id}
                    done={s.status === 'DONE'}
                    leading={
                      <Checkbox
                        checked={s.status === 'DONE'}
                        label={`Step ${s.order}: ${s.title}`}
                        locked={s.locked}
                        lockedHint={prev ? `Finish ‘${prev.title}’ first.` : undefined}
                        onChange={(c) => (c ? completeId(s.id) : reopenId(s.id))}
                      />
                    }
                    title={`${s.order}. ${s.title}`}
                  />
                );
              })}
            </ListContainer>
            <WashingMachineOffer task={task} />
          </section>
        ) : (
          <div>
            {done ? (
              <Button variant="secondary" write loading={toggle.reopening} onClick={() => reopenId(task.id)}>
                Mark as not done
              </Button>
            ) : (
              <Button variant="primary" write loading={toggle.completing} onClick={() => completeId(task.id)}>
                Mark as done
              </Button>
            )}
          </div>
        )}

        {task.notes ? (
          <section aria-labelledby="notes-heading">
            <SectionHeading id="notes-heading" title="Notes" first />
            <p className={`t-body ${styles.notes}`}>{task.notes}</p>
          </section>
        ) : null}
      </div>

      <div className={styles.actions}>
        <Button variant="secondary" icon={Pencil} onClick={() => setEditing(true)}>
          Edit
        </Button>
        <Button variant="dangerGhost" icon={Trash2} onClick={() => setConfirmDelete(true)}>
          Delete
        </Button>
      </div>

      <TaskFormSheet open={editing} onOpenChange={setEditing} task={task} />
      <RescheduleSheet task={rescheduling ? task : null} onClose={() => setRescheduling(false)} />
      <CookedConfirmationSheet mealPlanId={toggle.cookedMealPlanId} onClose={toggle.closeCooked} />
      <ConfirmDialog
        open={confirmDelete}
        onOpenChange={setConfirmDelete}
        title="Delete this task?"
        description={task.mealPlanId ? 'The planned meal stays in your meal plan.' : "This can't be undone."}
        confirmLabel="Delete"
        tone="danger"
        loading={del.isPending}
        onConfirm={() =>
          del.mutate(
            { id: task.id, scope: recurring ? deleteScope : undefined },
            {
              onSuccess: () => {
                toast.show({ message: 'Task deleted', tone: 'success' });
                navigate('/day', { replace: true });
              },
              onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }),
            },
          )
        }
      >
        {recurring ? (
          <SegmentedControl<'THIS' | 'SERIES'>
            label="Delete"
            value={deleteScope}
            onChange={setDeleteScope}
            options={[
              { value: 'THIS', label: 'This one' },
              { value: 'SERIES', label: 'All repeats' },
            ]}
          />
        ) : null}
      </ConfirmDialog>
    </div>
  );
}
