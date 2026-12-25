import { useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bell, CalendarClock, ChefHat, CircleAlert, Clock, House, PackageMinus, Sun, TriangleAlert, type LucideIcon } from 'lucide-react';
import type { AppNotification, NotificationType } from '@/api/contract';
import { Button, EmptyState, ErrorState, LoadMore, LoadingState, PageHeader, SectionHeading, SkeletonRows, useToast } from '@/design-system';
import { page } from '@/app/layout/page';
import { useTimezone, useToday } from '@/app/hooks/useToday';
import { errorMessage } from '@/lib/errors/messages';
import { addDays, todayISO } from '@/lib/format/dates';
import { formatRelativeInstant } from '@/lib/format/time';
import { PageMenu } from '@/components/PageMenu';
import { loadMoreProps } from '@/lib/hooks/usePagedList';
import { useMarkAllRead, useMarkRead, useNotifications, useUnreadCount } from '../api/queries';
import styles from './NotificationsPage.module.css';

const ICONS: Record<NotificationType, { icon: LucideIcon; tone?: 'danger' | 'attention' }> = {
  TASK_REMINDER: { icon: Clock },
  CHORE_DUE: { icon: CalendarClock },
  CHORE_MISSED: { icon: CircleAlert, tone: 'danger' },
  EXPIRY_ALERT: { icon: TriangleAlert, tone: 'attention' },
  LOW_STOCK: { icon: PackageMinus, tone: 'attention' },
  COOKING_REMINDER: { icon: ChefHat },
  MORNING_BRIEFING: { icon: Sun },
  HOUSEHOLD: { icon: House },
};

/** S30 Notifications (DESIGN §15.8): Today, Yesterday, Earlier. */
export function NotificationsPage() {
  const navigate = useNavigate();
  const toast = useToast();
  const today = useToday();
  const tz = useTimezone();
  const list = useNotifications();
  const markRead = useMarkRead();
  const markAll = useMarkAllRead();

  const groups = useMemo(() => {
    const items = list.data?.items ?? [];
    const yesterday = addDays(today, -1);
    const dayOf = (n: AppNotification) => todayISO(tz, new Date(n.createdAt));
    return [
      { key: 'today', title: 'Today', items: items.filter((n) => dayOf(n) === today) },
      { key: 'yesterday', title: 'Yesterday', items: items.filter((n) => dayOf(n) === yesterday) },
      { key: 'earlier', title: 'Earlier', items: items.filter((n) => dayOf(n) < yesterday) },
    ].filter((g) => g.items.length);
  }, [list.data, today, tz]);

  // The server's count, so unread ones on pages not loaded yet still enable "Mark all read".
  const { data: unread = 0 } = useUnreadCount();

  const open = (n: AppNotification) => {
    if (!n.read) markRead.mutate(n.id);
    // A notification may have nowhere to go (API.md §7.7: targetPath is nullable); then reading it is enough.
    if (n.targetPath) navigate(n.targetPath);
  };

  return (
    <div className={page.container}>
      <PageHeader
        title="Notifications"
        actions={
          <>
          <Button
            variant="ghost"
            write
            disabled={!unread}
            loading={markAll.isPending}
            onClick={() => markAll.mutate(undefined, { onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) })}
          >
            Mark all read
          </Button>
          <PageMenu />
          </>
        }
      />
      {list.isPending ? (
        <LoadingState>
          <SkeletonRows count={6} />
        </LoadingState>
      ) : !list.data ? (
        <ErrorState title="Couldn't load notifications" reason={errorMessage(list.error)} onRetry={() => void list.refetch()} />
      ) : groups.length === 0 ? (
        <EmptyState icon={Bell} title="No notifications yet." description="Reminders, expiry alerts and household updates show up here." />
      ) : (
        <>
        {groups.map((g, i) => (
          <section key={g.key} className={i ? styles.group : undefined} aria-labelledby={`n-${g.key}`}>
            <SectionHeading id={`n-${g.key}`} title={g.title} count={g.items.length} first />
            <ul>
              {g.items.map((n) => {
                const { icon: Icon, tone } = ICONS[n.type];
                return (
                  <li key={n.id}>
                    <button type="button" className={`${styles.row} ${n.read ? '' : styles.unread}`} onClick={() => open(n)}>
                      {!n.read ? <span className={styles.dot} aria-hidden /> : null}
                      <span className={`${styles.icon} ${tone ? styles[tone] : ''}`} aria-hidden>
                        <Icon size={18} strokeWidth={1.75} />
                      </span>
                      <span className={styles.text}>
                        <span className={styles.title}>
                          {!n.read ? <span className="visually-hidden">Unread: </span> : null}
                          {n.title}
                        </span>
                        {n.body ? <span className={styles.body}>{n.body}</span> : null}
                      </span>
                      <span className={styles.time}>{formatRelativeInstant(n.createdAt, new Date(), tz)}</span>
                    </button>
                  </li>
                );
              })}
            </ul>
          </section>
        ))}
        <LoadMore {...loadMoreProps(list)} />
        </>
      )}
    </div>
  );
}
