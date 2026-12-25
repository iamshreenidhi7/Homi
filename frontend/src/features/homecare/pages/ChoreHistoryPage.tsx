import { useMemo } from 'react';
import { History } from 'lucide-react';
import type { ChoreOccurrence } from '@/api/contract';
import { Avatar, EmptyState, ErrorState, ListContainer, ListRow, LoadMore, LoadingState, PageHeader, SectionHeading, SkeletonRows, StatusText } from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { errorMessage } from '@/lib/errors/messages';
import { formatFullDate, formatRelativeDate } from '@/lib/format/dates';
import { CHORE_CATEGORY_LABELS, refFirstName, refName } from '@/lib/format/labels';
import { formatInstantTime } from '@/lib/format/time';
import { loadMoreProps } from '@/lib/hooks/usePagedList';
import { useChoreHistory } from '../api/queries';
import styles from '../components/homecare.module.css';

/** S13 Chore history: per-member counts, then a date-grouped list of done and missed chores (DESIGN §15.4). */
export function ChoreHistoryPage() {
  const today = useToday();
  const history = useChoreHistory();

  const days = useMemo(() => {
    const map = new Map<string, ChoreOccurrence[]>();
    (history.data?.occurrences.items ?? []).forEach((o) => map.set(o.dueDate, [...(map.get(o.dueDate) ?? []), o]));
    return Array.from(map.entries()).sort((a, b) => b[0].localeCompare(a[0]));
  }, [history.data]);

  return (
    <div className={page.container}>
      <PageHeader title="Chore history" subtitle="Last 30 days" back="/homecare" />
      {history.isPending ? (
        <LoadingState>
          <SkeletonRows count={6} />
        </LoadingState>
      ) : !history.data ? (
        <ErrorState title="Couldn't load chore history" reason={errorMessage(history.error)} onRetry={() => void history.refetch()} />
      ) : history.data.occurrences.items.length === 0 ? (
        <EmptyState icon={History} title="No completed chores in the last 30 days." />
      ) : (
        <>
          <section aria-labelledby="by-member">
            <SectionHeading id="by-member" title="By member" first />
            <ListContainer>
              {history.data.summary.map((s, i) => (
                <ListRow
                  key={s.member.id ?? `former-${i}`}
                  leading={<Avatar name={s.member.name} colourIndex={s.member.colourIndex} size={32} decorative />}
                  title={refName(s.member)}
                  meta={[`${s.done} done`, s.missed ? <StatusText key="m" tone="danger">{`${s.missed} missed`}</StatusText> : '0 missed']}
                />
              ))}
            </ListContainer>
          </section>
          {days.map(([date, items]) => (
            <section key={date} className={styles.group} aria-labelledby={`h-${date}`}>
              <SectionHeading id={`h-${date}`} title={date === today || formatRelativeDate(date, today) === 'Yesterday' ? `${formatRelativeDate(date, today)} · ${formatFullDate(date)}` : formatFullDate(date)} level={3} first />
              <ListContainer>
                {items.map((o) => (
                  <ListRow
                    key={o.id}
                    title={o.title}
                    done={o.status === 'DONE'}
                    meta={[
                      CHORE_CATEGORY_LABELS[o.category],
                      o.status === 'DONE' ? (
                        <StatusText key="d" tone="success">{`Done by ${refFirstName(o.completedBy, 'someone')}${o.completedAt ? ` at ${formatInstantTime(o.completedAt)}` : ''}`}</StatusText>
                      ) : (
                        <StatusText key="m" tone="danger">
                          Missed
                        </StatusText>
                      ),
                    ]}
                    trailing={<Avatar name={o.assignee?.name ?? null} colourIndex={o.assignee?.colourIndex} size={24} />}
                  />
                ))}
              </ListContainer>
            </section>
          ))}
          <LoadMore {...loadMoreProps(history)} />
        </>
      )}
    </div>
  );
}
