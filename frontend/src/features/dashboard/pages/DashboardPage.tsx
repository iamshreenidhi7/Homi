import { useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { CalendarCheck, ChefHat, ChevronRight, CircleAlert, CircleCheck, House, ListChecks, PackageMinus, Shirt, TriangleAlert, type LucideIcon } from 'lucide-react';
import type { Briefing, PantryItem, WhatsNextItem } from '@/api/contract';
import { Card, Checkbox, EmptyState, InlineError, LinkButton, MatchMeter, PageHeader, SkeletonBlock, SkeletonRows, StatusText } from '@/design-system';
import { page } from '@/app/layout/page';
import { useTimezone, useToday } from '@/app/hooks/useToday';
import { useMe } from '@/app/providers/AuthProvider';
import { useChoreOccurrences, useChores, useToggleChore } from '@/features/homecare';
import { NotificationBell } from '@/features/notifications';
import { usePantryItems } from '@/features/pantry';
import { CookedConfirmationSheet, useRecipes } from '@/features/recipes';
import { useDayTasks, useToggleTask } from '@/features/tasks';
import { ClothingPhoto, useClothes, useOutfitSuggestions } from '@/features/wardrobe';
import { daysBetween, formatLongDate, greetingFor, nowTime } from '@/lib/format/dates';
import { firstName, MEAL_TYPE_LABELS } from '@/lib/format/labels';
import { formatTime } from '@/lib/format/time';
import { useBriefing, useWhatsNext } from '../api/queries';
import styles from '../components/dashboard.module.css';

/** S6 Home dashboard (DESIGN §15.2). Cards with nothing to show are hidden, except What's Next. */
export function DashboardPage() {
  const me = useMe();
  const today = useToday();
  const tz = useTimezone();
  return (
    <div className={page.container}>
      <PageHeader
        title={`${greetingFor(nowTime(tz))}, ${firstName(me.name)}`}
        documentTitle="Home"
        subtitle={formatLongDate(today)}
        actions={<NotificationBell />}
      />
      <WelcomeCard />
      <div className={styles.layout}>
        <div className={styles.column}>
          <WhatsNextCard />
          <BriefingCard />
          <TodayCard />
        </div>
        <div className={styles.column}>
          <KitchenCard />
          <OutfitCard />
        </div>
      </div>
    </div>
  );
}

/** PRD §13.2, new user: nothing added anywhere yet, so the dashboard points to Quick start. */
function WelcomeCard() {
  const today = useToday();
  const pantry = usePantryItems({});
  const chores = useChores();
  const clothes = useClothes({});
  const tasks = useDayTasks(today);
  const isNew = pantry.data?.totalItems === 0 && chores.data?.length === 0 && clothes.data?.totalItems === 0 && tasks.data?.length === 0;
  if (!isNew) return null;
  return (
    <div className={styles.welcome}>
      <Card as="section" aria-label="Get started">
        <EmptyState
          icon={House}
          title="Welcome to HOMI! Let's set up your home."
          description="Add a few things from your kitchen, a chore and some clothes to get ideas from day one."
          action={
            <LinkButton variant="primary" to="/onboarding/start">
              Open Quick start
            </LinkButton>
          }
        />
      </Card>
    </div>
  );
}

function DashCard({ id, title, link, children }: { id: string; title: string; link?: { to: string; label: string }; children: ReactNode }) {
  return (
    <Card as="section" aria-labelledby={id}>
      <div className={styles.card}>
        <div className={styles.cardHead}>
          <h2 id={id} className="t-h3">
            {title}
          </h2>
          {link ? (
            <LinkButton variant="ghost" size="sm" to={link.to}>
              {link.label}
            </LinkButton>
          ) : null}
        </div>
        {children}
      </div>
    </Card>
  );
}

/** DESIGN §7.16: up to 3 ranked actions with a reason and one inline action. */
function WhatsNextCard() {
  const next = useWhatsNext();
  const task = useToggleTask();
  const chore = useToggleChore();
  const [leaving, setLeaving] = useState<string | null>(null);

  /** Quick-complete needs the task or chore ID; an item without one (the grocery run) only opens its screen. */
  const complete = (item: WhatsNextItem, targetId: string) => {
    setLeaving(targetId);
    const onSettled = () => setLeaving(null);
    window.setTimeout(() => (item.quickAction === 'COMPLETE_TASK' ? task : chore).markDone(targetId, { onSettled }), 200);
  };

  return (
    <DashCard id="next-h" title="What's next">
      {next.isPending ? (
        <SkeletonRows count={3} />
      ) : next.error ? (
        <InlineError message="Couldn't load what's next." onRetry={() => void next.refetch()} />
      ) : next.data.length === 0 ? (
        // PRD shows an emoji here; DESIGN §10.2 forbids emoji, so the text stands alone.
        <p className={styles.caughtUp}>
          <CircleCheck size={20} strokeWidth={1.75} aria-hidden />
          You're all caught up
        </p>
      ) : (
        <ol className={styles.list} aria-live="polite">
          {next.data.map((item) => (
            <li key={`${item.kind}-${item.targetId ?? item.rank}`} className={`${styles.nextRow} ${item.targetId && leaving === item.targetId ? styles.leaving : ''}`}>
              <span className={styles.rank} aria-hidden>
                {item.rank}
              </span>
              <span className={styles.nextText}>
                <Link to={item.targetPath} className="t-strong" style={{ color: 'inherit' }}>
                  {item.title}
                </Link>
                <span className={`${styles.reason} ${styles[item.reasonSeverity]}`}>{item.reason}</span>
              </span>
              {item.quickAction === 'OPEN' || !item.targetId ? (
                <LinkButton variant="ghost" size="sm" to={item.targetPath}>
                  Open
                </LinkButton>
              ) : (
                <Checkbox
                  checked={leaving === item.targetId}
                  label={`Mark ${item.title} as done`}
                  onChange={(c) => c && item.targetId && complete(item, item.targetId)}
                />
              )}
            </li>
          ))}
        </ol>
      )}
      <CookedConfirmationSheet mealPlanId={task.cookedMealPlanId} onClose={task.closeCooked} />
    </DashCard>
  );
}

function SummaryRow({ to, icon: Icon, children }: { to: string; icon: LucideIcon; children: ReactNode }) {
  return (
    <Link to={to} className={styles.summaryRow}>
      <Icon size={20} strokeWidth={1.75} aria-hidden />
      <span className={styles.summaryText}>{children}</span>
      <ChevronRight size={18} strokeWidth={1.75} className={styles.chevron} aria-hidden />
    </Link>
  );
}

function plural(n: number, one: string, many = `${one}s`) {
  return `${n} ${n === 1 ? one : many}`;
}

function joinNames(names: string[]) {
  if (names.length <= 1) return names.join('');
  return `${names.slice(0, -1).join(', ')} and ${names[names.length - 1]}`;
}

/** DESIGN §7.17. Hidden before the briefing time (`204`). Rows with nothing to report are left out. */
function BriefingCard() {
  const me = useMe();
  const today = useToday();
  const briefing = useBriefing();
  if (briefing.error && !briefing.data)
    return (
      <DashCard id="briefing-h" title="Morning briefing">
        <InlineError message="Couldn't load your briefing." onRetry={() => void briefing.refetch()} />
      </DashCard>
    );
  if (briefing.isPending || !briefing.data) return null;
  const b: Briefing = briefing.data;
  const parts = [b.tasksToday.count ? plural(b.tasksToday.count, 'task') : null, b.choresToday.count ? plural(b.choresToday.count, 'chore') : null].filter(Boolean);
  const expiringNames = b.expiringSoon.map((e) => e.name);
  const withinDays = Math.max(0, ...b.expiringSoon.map((e) => daysBetween(today, e.expiryDate)));
  return (
    <Card as="section" aria-labelledby="briefing-h">
      <div className={styles.card}>
        <div>
          <h2 id="briefing-h" className="t-h3" style={{ margin: 0 }}>
            Good morning, {firstName(me.name)}
          </h2>
          <p className="t-small t-secondary" style={{ margin: 0 }}>
            {formatLongDate(b.date)}
          </p>
        </div>
        <div className={styles.list}>
          {parts.length ? (
            <SummaryRow to="/day" icon={ListChecks}>
              Today: {parts.join(', ')}
            </SummaryRow>
          ) : null}
          {expiringNames.length ? (
            <SummaryRow to="/kitchen/pantry" icon={TriangleAlert}>
              {joinNames(expiringNames.slice(0, 3))}
              {expiringNames.length > 3 ? ` and ${expiringNames.length - 3} more` : ''} {expiringNames.length === 1 ? 'expires' : 'expire'} {withinDays === 0 ? 'today' : `within ${plural(withinDays, 'day')}`}
            </SummaryRow>
          ) : null}
          {b.lowStockCount ? (
            <SummaryRow to="/kitchen/shopping" icon={PackageMinus}>
              {plural(b.lowStockCount, 'item')} running low
            </SummaryRow>
          ) : null}
          {b.mealSuggestion ? (
            <SummaryRow to={`/kitchen/recipes/${b.mealSuggestion.id}`} icon={ChefHat}>
              {b.mealSuggestion.name} · {b.mealSuggestion.matchScore}% match
            </SummaryRow>
          ) : null}
          {b.missedYesterday.length ? (
            <SummaryRow to="/homecare" icon={CircleAlert}>
              {plural(b.missedYesterday.length, 'chore')} missed yesterday
            </SummaryRow>
          ) : null}
          {b.outfitSuggestion ? (
            <Link to="/wardrobe/outfits" className={styles.summaryRow} aria-label="Today's outfit idea">
              <Shirt size={20} strokeWidth={1.75} aria-hidden />
              <span className={styles.thumbs}>
                {b.outfitSuggestion.items.slice(0, 4).map((i) => (
                  <ClothingPhoto key={i.id} item={i} size={18} />
                ))}
              </span>
              <ChevronRight size={18} strokeWidth={1.75} className={styles.chevron} aria-hidden />
            </Link>
          ) : null}
        </div>
      </div>
    </Card>
  );
}

/** Today summary: "3 of 7 done" and the next 3 open tasks or chores. */
function TodayCard() {
  const today = useToday();
  const tasks = useDayTasks(today);
  const chores = useChoreOccurrences({ from: today, to: today, assignee: ['me'] });
  if (tasks.isPending || chores.isPending)
    return (
      <DashCard id="today-h" title="Today">
        <SkeletonRows count={3} />
      </DashCard>
    );
  if (tasks.error || chores.error)
    return (
      <DashCard id="today-h" title="Today">
        <InlineError
          message="Couldn't load today."
          onRetry={() => {
            void tasks.refetch();
            void chores.refetch();
          }}
        />
      </DashCard>
    );
  const items = [
    ...tasks.data.filter((t) => t.dueDate === today).map((t) => ({ id: t.id, title: t.title, time: t.dueTime, done: t.status === 'DONE', to: `/day/task/${t.id}` })),
    ...chores.data.map((c) => ({ id: c.id, title: c.title, time: c.dueTime, done: c.status === 'DONE', to: '/homecare' })),
  ];
  if (!items.length) return null;
  const done = items.filter((i) => i.done).length;
  const upcoming = items
    .filter((i) => !i.done)
    .sort((a, b) => (a.time ?? '99').localeCompare(b.time ?? '99'))
    .slice(0, 3);
  return (
    <DashCard id="today-h" title="Today" link={{ to: '/day', label: 'Open My Day' }}>
      <p className="t-body" style={{ margin: 0 }}>
        <span className="t-strong">
          {done} of {items.length}
        </span>{' '}
        done
      </p>
      {upcoming.length ? (
        <div className={styles.list}>
          {upcoming.map((i) => (
            <SummaryRow key={i.id} to={i.to} icon={CalendarCheck}>
              {i.title}
              {i.time ? <span className="t-secondary"> · {formatTime(i.time)}</span> : null}
            </SummaryRow>
          ))}
        </div>
      ) : (
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          Everything for today is done.
        </p>
      )}
    </DashCard>
  );
}

function expiryText(item: PantryItem, today: string) {
  if (!item.nearestExpiryDate) return null;
  const d = daysBetween(today, item.nearestExpiryDate);
  if (d < 0) return { text: 'Expired', tone: 'danger' as const };
  if (d === 0) return { text: 'Expires today', tone: 'danger' as const };
  return { text: d === 1 ? 'Expires tomorrow' : `Expires in ${d} days`, tone: 'attention' as const };
}

/** Kitchen: up to 3 expiring items, low-stock count, one meal idea. */
function KitchenCard() {
  const today = useToday();
  const expiring = usePantryItems({ status: ['EXPIRING_SOON', 'EXPIRED'] });
  const low = usePantryItems({ status: ['LOW_STOCK', 'OUT_OF_STOCK'] });
  const recipes = useRecipes({});
  if (expiring.isPending || low.isPending || recipes.isPending)
    return (
      <DashCard id="kitchen-h" title="Kitchen">
        <SkeletonRows count={3} />
      </DashCard>
    );
  const failed = [expiring, low, recipes].filter((q) => q.error && !q.data);
  if (failed.length)
    return (
      <DashCard id="kitchen-h" title="Kitchen">
        <InlineError message="Couldn't load your kitchen." onRetry={() => failed.forEach((q) => void q.refetch())} />
      </DashCard>
    );
  const exp = (expiring.data?.items ?? []).slice().sort((a, b) => (a.nearestExpiryDate ?? '').localeCompare(b.nearestExpiryDate ?? '')).slice(0, 3);
  const lowCount = low.data?.totalItems ?? 0;
  const meal = (recipes.data?.items ?? []).find((r) => !r.missingEssential.length);
  if (!exp.length && !lowCount && !meal) return null;
  return (
    <DashCard id="kitchen-h" title="Kitchen" link={{ to: '/kitchen', label: 'Open Kitchen' }}>
      <div className={styles.list}>
        {exp.map((i) => {
          const e = expiryText(i, today);
          return (
            <SummaryRow key={i.id} to="/kitchen/pantry" icon={TriangleAlert}>
              {i.ingredient.name}
              {e ? (
                <>
                  {' · '}
                  <StatusText tone={e.tone}>{e.text}</StatusText>
                </>
              ) : null}
            </SummaryRow>
          );
        })}
        {lowCount ? (
          <SummaryRow to="/kitchen/shopping" icon={PackageMinus}>
            {plural(lowCount, 'item')} running low
          </SummaryRow>
        ) : null}
        {meal ? (
          <Link to={`/kitchen/recipes/${meal.id}`} className={styles.summaryRow}>
            <ChefHat size={20} strokeWidth={1.75} aria-hidden />
            <span className={styles.summaryText}>
              {meal.name}
              <span className="t-small t-secondary"> · {MEAL_TYPE_LABELS[meal.mealTypes[0] ?? 'DINNER']}</span>
            </span>
            <MatchMeter score={meal.matchScore} />
          </Link>
        ) : null}
      </div>
    </DashCard>
  );
}

/** Outfit idea, only when the wardrobe has items. */
function OutfitCard() {
  const clothes = useClothes({});
  const has = (clothes.data?.totalItems ?? 0) > 0;
  const ideas = useOutfitSuggestions('COLLEGE_OFFICE', null, 0);
  const failed = [clothes, ideas].filter((q) => q.error && !q.data);
  if (clothes.error ? failed.length : has && failed.length)
    return (
      <DashCard id="outfit-h" title="Outfit for today">
        <InlineError message="Couldn't load an outfit idea." onRetry={() => failed.forEach((q) => void q.refetch())} />
      </DashCard>
    );
  if (!has) return null;
  if (ideas.isPending)
    return (
      <DashCard id="outfit-h" title="Outfit for today">
        <SkeletonBlock height={72} />
      </DashCard>
    );
  const first = ideas.data?.suggestions[0];
  if (!first) return null;
  return (
    <DashCard id="outfit-h" title="Outfit for today" link={{ to: '/wardrobe/outfits', label: 'See outfits' }}>
      <div className={styles.thumbs} role="img" aria-label={`Suggested outfit: ${first.items.map((i) => i.name ?? i.category.toLowerCase()).join(', ')}`}>
        {first.items.slice(0, 4).map((i) => (
          <ClothingPhoto key={i.id} item={i} size={20} />
        ))}
      </div>
      <p className="t-small t-secondary" style={{ margin: 0 }}>
        {first.reason}
      </p>
    </DashCard>
  );
}
